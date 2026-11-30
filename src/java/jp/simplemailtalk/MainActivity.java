package jp.simplemailtalk;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    // Muse app-like dark palette
    static final int COL_BG = Color.rgb(15, 15, 16);
    static final int COL_BAR = Color.rgb(27, 27, 30);
    static final int COL_MINE = Color.rgb(47, 74, 103);
    static final int COL_THEIRS = Color.rgb(38, 38, 43);
    static final int COL_TEXT = Color.rgb(245, 245, 245);
    static final int COL_SUB = Color.rgb(138, 138, 142);
    static final int COL_BTN = Color.rgb(42, 42, 46);

    private Button iconButton(String glyph) {
        Button b = new Button(this);
        b.setText(glyph);
        b.setTextSize(23);
        b.setTextColor(COL_TEXT);
        b.setBackground(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(32, 6, 32, 6);
        return b;
    }

    static Button darkButton(Activity a, String label) {
        Button b = new Button(a);
        b.setText(label);
        b.setTextColor(COL_TEXT);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(16);
        bg.setColor(COL_BTN);
        b.setBackground(bg);
        return b;
    }

    private ChatDb db;
    private ListView listView;
    private EditText input;
    private Button sendBtn;
    private BubbleAdapter adapter;
    private final List<ChatDb.Row> rows = new ArrayList<>();
    private final Handler handler = new Handler();
    private boolean fetching = false;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            fetchNew();
            handler.postDelayed(this, 90000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new ChatDb(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COL_BG);

        if (getActionBar() != null) {
            getActionBar().hide();
        }
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(28, 20, 16, 20);
        top.setBackgroundColor(COL_BAR);
        View spacer = new View(this);
        // Height must be 0: a bare View with WRAP_CONTENT height expands to
        // the full AT_MOST size (View.getDefaultSize) and eats the screen.
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 0, 1));
        Button textSizeBtn = iconButton("Aa");
        textSizeBtn.setTextSize(15);
        textSizeBtn.setOnClickListener(v -> showTextSizeDialog());
        // Show the language you switch TO: EN while in Japanese, JP in English.
        Button langBtn = iconButton(Ui.en(this) ? "JP" : "EN");
        langBtn.setTextSize(15);
        langBtn.setOnClickListener(v -> {
            Ui.setEn(this, !Ui.en(this));
            recreate();
        });
        Button refreshBtn = iconButton("↻");
        refreshBtn.setOnClickListener(v -> fetchNew());
        Button settingsBtn = iconButton("⚙");
        settingsBtn.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        top.addView(spacer);
        top.addView(textSizeBtn);
        top.addView(langBtn);
        top.addView(refreshBtn);
        top.addView(settingsBtn);
        root.addView(top);

        listView = new ListView(this);
        listView.setDivider(null);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        adapter = new BubbleAdapter();
        listView.setAdapter(adapter);
        root.addView(listView);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(24, 14, 24, 26);
        bottom.setBackgroundColor(COL_BG);

        // Muse-like floating pill composer with a round send button
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setCornerRadius(90);
        pillBg.setColor(COL_THEIRS);
        pillBg.setStroke(2, Color.rgb(58, 58, 62));
        pill.setBackground(pillBg);
        pill.setPadding(30, 8, 10, 8);
        pill.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        input = new EditText(this);
        input.setHint(Ui.hint(this));
        input.setTextSize(Ui.textSp(this));
        input.setHintTextColor(COL_SUB);
        input.setTextColor(COL_TEXT);
        input.setBackground(null);
        input.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        sendBtn = new Button(this);
        sendBtn.setText("↑");
        sendBtn.setTextSize(23);
        sendBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        sendBtn.setTextColor(Color.rgb(245, 245, 245));
        sendBtn.setMinWidth(0);
        sendBtn.setMinimumWidth(0);
        sendBtn.setMinHeight(0);
        sendBtn.setMinimumHeight(0);
        sendBtn.setPadding(0, 0, 0, 6);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.rgb(143, 88, 81)); // Muse send-button terracotta (sampled)
        sendBtn.setBackground(circle);
        int d = (int) (46 * getResources().getDisplayMetrics().density);
        sendBtn.setLayoutParams(new LinearLayout.LayoutParams(d, d));
        sendBtn.setAlpha(0.35f);
        sendBtn.setOnClickListener(v -> sendCurrent());
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                sendBtn.setAlpha(s.toString().trim().isEmpty() ? 0.35f : 1.0f);
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });

        pill.addView(input);
        pill.addView(sendBtn);
        bottom.addView(pill);
        root.addView(bottom);

        setContentView(root);
        reloadRows();

        if (!Mailer.configured(this)) {
            startActivity(new Intent(this, SettingsActivity.class));
            Toast.makeText(this, Ui.setupFirst(this), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(poll);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(poll);
    }

    private void showTextSizeDialog() {
        final int[] sizes = {14, 16, 18, 20};
        int cur = Ui.textSp(this);
        int checked = 1;
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i] == cur) {
                checked = i;
            }
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(Ui.textSizeTitle(this))
                .setSingleChoiceItems(Ui.textSizes(this), checked, (d, which) -> {
                    Ui.setTextSp(this, sizes[which]);
                    input.setTextSize(sizes[which]);
                    reloadRows();
                    d.dismiss();
                })
                .show();
    }

    private void reloadRows() {
        rows.clear();
        rows.addAll(db.all());
        adapter.notifyDataSetChanged();
        if (!rows.isEmpty()) {
            listView.setSelection(rows.size() - 1);
        }
    }

    private void sendCurrent() {
        final String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        if (!Mailer.configured(this)) {
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        sendBtn.setEnabled(false);
        new Thread(() -> {
            try {
                Mailer.from(MainActivity.this).send(text);
                db.addSent(text, System.currentTimeMillis());
                runOnUiThread(() -> {
                    input.setText("");
                    sendBtn.setEnabled(true);
                    reloadRows();
                });
            } catch (final Exception e) {
                runOnUiThread(() -> {
                    sendBtn.setEnabled(true);
                    Toast.makeText(MainActivity.this,
                            Ui.sendFail(MainActivity.this) + shortError(e),
                            Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void fetchNew() {
        if (fetching || !Mailer.configured(this)) {
            return;
        }
        fetching = true;
        new Thread(() -> {
            boolean changed = false;
            String error = null;
            try {
                Mailer.FetchResult res = Mailer.from(MainActivity.this)
                        .fetch(db.lastUid());
                if (res.validityChanged) {
                    db.resetIncomingUids();
                    changed = true;
                }
                for (Mailer.Incoming in : res.messages) {
                    if (db.storeIncoming(in.uid, cleanBody(in.body), in.ts)) {
                        changed = true;
                    }
                }
                Mailer.saveFetchState(MainActivity.this, res.uidValidity, res.seenUid);
            } catch (Exception e) {
                error = shortError(e);
            }
            fetching = false;
            final boolean didChange = changed;
            final String err = error;
            runOnUiThread(() -> {
                if (didChange) {
                    reloadRows();
                } else if (err != null) {
                    Toast.makeText(MainActivity.this, Ui.fetchFail(MainActivity.this) + err,
                            Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }

    /** Strip quoted history / signature noise from a reply body, keep the fresh text. */
    private String cleanBody(String body) {
        String[] lines = body.replace("\r\n", "\n").split("\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith(">")) {
                break;
            }
            if (t.equals("--") || t.startsWith("On ") && t.endsWith("wrote:")) {
                break;
            }
            sb.append(line).append("\n");
        }
        String r = sb.toString().trim();
        return r.isEmpty() ? body.trim() : r;
    }

    private String shortError(Exception e) {
        String m = e.getMessage();
        if (m == null || m.isEmpty()) {
            m = e.getClass().getSimpleName();
        }
        return m.length() > 80 ? m.substring(0, 80) : m;
    }

    private class BubbleAdapter extends BaseAdapter {
        private final SimpleDateFormat fmt =
                new SimpleDateFormat("M/d HH:mm", Locale.JAPAN);

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ChatDb.Row row = rows.get(position);
            LinearLayout cell = new LinearLayout(MainActivity.this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setPadding(12, 6, 12, 6);
            boolean mine = row.dir == 1;
            cell.setGravity(mine ? Gravity.END : Gravity.START);

            TextView bubble = new TextView(MainActivity.this);
            bubble.setText(row.body);
            bubble.setTextSize(Ui.textSp(MainActivity.this));
            bubble.setTextColor(COL_TEXT);
            bubble.setPadding(24, 14, 24, 14);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(28);
            bg.setColor(mine ? COL_MINE : COL_THEIRS);
            bubble.setBackground(bg);
            bubble.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.78));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.gravity = mine ? Gravity.END : Gravity.START;
            cell.addView(bubble, blp);

            TextView time = new TextView(MainActivity.this);
            time.setText(fmt.format(new Date(row.ts)));
            time.setTextSize(11);
            time.setTextColor(COL_SUB);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.gravity = mine ? Gravity.END : Gravity.START;
            cell.addView(time, tlp);
            return cell;
        }
    }
}
