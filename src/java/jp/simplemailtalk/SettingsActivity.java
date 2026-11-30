package jp.simplemailtalk;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private EditText toAddress, email, pass, smtpHost, smtpPort, imapHost, imapPort;
    private CheckBox smtpSsl, imapSsl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(Ui.settingsTitle(this));

        SharedPreferences p = getSharedPreferences(Mailer.PREFS, MODE_PRIVATE);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(32, 24, 32, 24);
        col.setBackgroundColor(MainActivity.COL_BG);

        toAddress = addField(col, Ui.recipient(this), p.getString("to_address", ""), false,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                        | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        email = addField(col, Ui.email(this), p.getString("email", ""), false,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                        | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        pass = addField(col, Ui.password(this),
                SecretStore.get(p), true, 0);

        smtpHost = addField(col, Ui.smtpHost(this), p.getString("smtp_host", ""), false,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
                        | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        smtpPort = addField(col, Ui.smtpPort(this), String.valueOf(p.getInt("smtp_port", 465)), false,
                InputType.TYPE_CLASS_NUMBER);
        smtpSsl = addCheck(col, Ui.smtpSsl(this), p.getBoolean("smtp_ssl", true));

        imapHost = addField(col, Ui.imapHost(this), p.getString("imap_host", ""), false,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
                        | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        imapPort = addField(col, Ui.imapPort(this), String.valueOf(p.getInt("imap_port", 993)), false,
                InputType.TYPE_CLASS_NUMBER);
        imapSsl = addCheck(col, Ui.imapSsl(this), p.getBoolean("imap_ssl", true));

        Button presetBtn = MainActivity.darkButton(this, Ui.presetChoose(this));
        presetBtn.setOnClickListener(v -> showPresetDialog());
        col.addView(presetBtn);

        Button saveBtn = MainActivity.darkButton(this, Ui.save(this));
        saveBtn.setOnClickListener(v -> {
            if (smtpHost.getText().toString().trim().isEmpty()
                    || imapHost.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, Ui.enterHost(this), Toast.LENGTH_LONG).show();
                return;
            }
            boolean identityChanged =
                    !p.getString("email", "").equals(email.getText().toString().trim())
                    || !p.getString("imap_host", "").equals(
                            imapHost.getText().toString().trim());
            SharedPreferences.Editor e = p.edit();
            if (identityChanged) {
                e.remove("imap_uidvalidity");
                e.remove("imap_seen_uid");
            }
            e.putString("to_address", toAddress.getText().toString().trim());
            e.putString("email", email.getText().toString().trim());
            e.putString("smtp_host", smtpHost.getText().toString().trim());
            e.putInt("smtp_port", parsePort(smtpPort.getText().toString(), 465));
            e.putBoolean("smtp_ssl", smtpSsl.isChecked());
            e.putString("imap_host", imapHost.getText().toString().trim());
            e.putInt("imap_port", parsePort(imapPort.getText().toString(), 993));
            e.putBoolean("imap_ssl", imapSsl.isChecked());
            e.apply();
            if (identityChanged) {
                new ChatDb(this).resetIncomingUids();
            }
            if (SecretStore.put(p, pass.getText().toString())) {
                Toast.makeText(this, Ui.saved(this), Toast.LENGTH_SHORT).show();
                finish();
            } else {
                Toast.makeText(this, Ui.passSaveFail(this), Toast.LENGTH_LONG).show();
            }
        });
        col.addView(saveBtn);

        TextView note = new TextView(this);
        note.setText(Ui.note(this));
        note.setTextSize(12);
        note.setTextColor(MainActivity.COL_SUB);
        col.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(MainActivity.COL_BG);
        scroll.addView(col);
        setContentView(scroll);
    }

    // name, smtp host, smtp port, smtp ssl, imap host, imap port, imap ssl
    private static final Object[][] PRESETS = {
            {"Gmail", "smtp.gmail.com", 465, true, "imap.gmail.com", 993, true},
            {"Outlook", "smtp.office365.com", 587, false,
                    "outlook.office365.com", 993, true},
            {"Yahoo! Mail", "smtp.mail.yahoo.com", 465, true,
                    "imap.mail.yahoo.com", 993, true},
            {"iCloud", "smtp.mail.me.com", 587, false,
                    "imap.mail.me.com", 993, true},
    };

    private void showPresetDialog() {
        new android.app.AlertDialog.Builder(this)
                .setTitle(Ui.presetTitle(this))
                .setItems(Ui.presetNames(), (d, which) -> {
                    Object[] p = PRESETS[which];
                    smtpHost.setText((String) p[1]);
                    smtpPort.setText(String.valueOf(p[2]));
                    smtpSsl.setChecked((Boolean) p[3]);
                    imapHost.setText((String) p[4]);
                    imapPort.setText(String.valueOf(p[5]));
                    imapSsl.setChecked((Boolean) p[6]);
                })
                .show();
    }

    private EditText addField(LinearLayout col, String label, String initial,
                              boolean password, int inputType) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13);
        tv.setTextColor(MainActivity.COL_SUB);
        col.addView(tv);
        EditText et = new EditText(this);
        et.setText(initial);
        et.setTextColor(MainActivity.COL_TEXT);
        et.setHintTextColor(MainActivity.COL_SUB);
        et.setSingleLine(true);
        if (password) {
            et.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        } else if (inputType != 0) {
            et.setInputType(inputType);
        }
        col.addView(et);
        return et;
    }

    private CheckBox addCheck(LinearLayout col, String label, boolean initial) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(MainActivity.COL_TEXT);
        cb.setChecked(initial);
        col.addView(cb);
        return cb;
    }

    private int parsePort(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
