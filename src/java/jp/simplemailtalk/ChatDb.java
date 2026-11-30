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
        super(c, "chat.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE msgs (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "dir INTEGER, body TEXT, ts INTEGER, uid INTEGER)");
        db.execSQL("CREATE UNIQUE INDEX idx_uid ON msgs(uid) WHERE uid IS NOT NULL");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
    }

    public void addSent(String body, long ts) {
        ContentValues v = new ContentValues();
        v.put("dir", 1);
        v.put("body", body);
        v.put("ts", ts);
        getWritableDatabase().insert("msgs", null, v);
    }

    /** Returns true if newly inserted. */
    public boolean addIncoming(long uid, String body, long ts) {
        ContentValues v = new ContentValues();
        v.put("dir", 0);
        v.put("body", body);
        v.put("ts", ts);
        v.put("uid", uid);
        return getWritableDatabase().insertWithOnConflict("msgs", null, v,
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
