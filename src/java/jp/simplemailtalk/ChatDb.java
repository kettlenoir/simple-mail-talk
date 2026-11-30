package jp.simplemailtalk;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class ChatDb extends SQLiteOpenHelper {

    public static class Row {
        public int dir; // 1 = sent by user, 0 = from Muse
        public String body;
        public long ts;
    }

    public ChatDb(Context c) {
        super(c, "chat.db", null, 2);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE msgs (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "dir INTEGER, body TEXT, ts INTEGER, uid INTEGER)");
        db.execSQL("CREATE UNIQUE INDEX idx_uid ON msgs(uid) WHERE uid IS NOT NULL");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        if (oldV < 2) {
            // v1 could accumulate duplicate incoming rows: a UID reset
            // detached the stored uids (NULL), and the re-fetch then inserted
            // fresh rows next to the detached ones (NULLs never conflict
            // under the unique index). Drop the extra copies, preferring the
            // row that carries a uid, else the earliest row.
            db.execSQL("DELETE FROM msgs WHERE dir = 0 AND EXISTS ("
                    + "SELECT 1 FROM msgs o WHERE o.dir = 0"
                    + " AND o.body = msgs.body AND o.ts = msgs.ts AND o.id != msgs.id"
                    + " AND ((o.uid IS NOT NULL AND msgs.uid IS NULL)"
                    + " OR ((o.uid IS NULL) = (msgs.uid IS NULL) AND o.id < msgs.id)))");
        }
    }

    public void addSent(String body, long ts) {
        ContentValues v = new ContentValues();
        v.put("dir", 1);
        v.put("body", body);
        v.put("ts", ts);
        getWritableDatabase().insert("msgs", null, v);
    }

    /**
     * Store an incoming message exactly once. Returns true only when a new
     * row was inserted (i.e. the display changes).
     *
     * After a UID reset (resetIncomingUids) the stored rows carry NULL uids,
     * which the unique index cannot match against. So before inserting,
     * look for a detached twin (same body and timestamp) and reattach the
     * new uid to it instead of adding a duplicate row.
     */
    public boolean storeIncoming(long uid, String body, long ts) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT id FROM msgs WHERE uid = ?",
                new String[]{String.valueOf(uid)});
        boolean tracked = c.moveToFirst();
        c.close();
        if (tracked) {
            return false;
        }
        Cursor twin = db.rawQuery("SELECT id FROM msgs WHERE dir = 0"
                        + " AND uid IS NULL AND body = ? AND ts = ?"
                        + " ORDER BY id ASC LIMIT 1",
                new String[]{body, String.valueOf(ts)});
        if (twin.moveToFirst()) {
            long id = twin.getLong(0);
            twin.close();
            ContentValues v = new ContentValues();
            v.put("uid", uid);
            db.update("msgs", v, "id = ?", new String[]{String.valueOf(id)});
            return false;
        }
        twin.close();
        ContentValues v = new ContentValues();
        v.put("dir", 0);
        v.put("body", body);
        v.put("ts", ts);
        v.put("uid", uid);
        return db.insertWithOnConflict("msgs", null, v,
                SQLiteDatabase.CONFLICT_IGNORE) != -1;
    }

    /**
     * Detach stored UIDs from incoming rows (used when the server renumbers
     * UIDs, or the account changes). History stays visible; the NULL uids no
     * longer collide with the new numbering.
     */
    public void resetIncomingUids() {
        getWritableDatabase().execSQL("UPDATE msgs SET uid = NULL WHERE dir = 0");
    }

    public long lastUid() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(MAX(uid), 0) FROM msgs", null);
        long r = 0;
        if (c.moveToFirst()) {
            r = c.getLong(0);
        }
        c.close();
        return r;
    }

    public List<Row> all() {
        List<Row> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("msgs", new String[]{"dir", "body", "ts"},
                null, null, null, null, "ts ASC, id ASC");
        while (c.moveToNext()) {
            Row r = new Row();
            r.dir = c.getInt(0);
            r.body = c.getString(1);
            r.ts = c.getLong(2);
            out.add(r);
        }
        c.close();
        return out;
    }
}
