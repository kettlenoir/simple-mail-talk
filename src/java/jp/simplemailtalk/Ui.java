package jp.simplemailtalk;

import android.content.Context;
import android.content.SharedPreferences;

/** UI preferences (text size, language) and bilingual strings. */
public class Ui {

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Mailer.PREFS, Context.MODE_PRIVATE);
    }

    static boolean en(Context c) {
        return "en".equals(prefs(c).getString("ui_lang", "ja"));
    }

    static void setEn(Context c, boolean en) {
        prefs(c).edit().putString("ui_lang", en ? "en" : "ja").apply();
    }

    static int textSp(Context c) {
        return prefs(c).getInt("ui_text_sp", 16);
    }

    static void setTextSp(Context c, int sp) {
        prefs(c).edit().putInt("ui_text_sp", sp).apply();
    }

    // ---- strings ----
    static String hint(Context c)        { return en(c) ? "Message" : "メッセージ"; }
    static String setupFirst(Context c)  { return en(c) ? "Please set up your mail account first"
                                                        : "最初にメール設定を入れてね"; }
    static String sendFail(Context c)    { return en(c) ? "Couldn't send: " : "送信できなかった: "; }
    static String fetchFail(Context c)   { return en(c) ? "Couldn't fetch: " : "受信できなかった: "; }
    static String textSizeTitle(Context c) { return en(c) ? "Text size" : "文字サイズ"; }
    static String[] textSizes(Context c) {
        return en(c) ? new String[]{"Small", "Medium", "Large", "Extra large"}
                     : new String[]{"小", "中", "大", "特大"};
    }

    static String recipient(Context c) { return en(c) ? "Recipient email" : "宛先メールアドレス"; }
    static String settingsTitle(Context c) { return en(c) ? "Mail settings" : "メール設定"; }
    static String email(Context c)    { return en(c) ? "Email" : "メールアドレス"; }
    static String password(Context c) { return en(c) ? "Password (app password for Gmail)"
                                                     : "パスワード（Gmailはアプリパスワード）"; }
    static String smtpHost(Context c) { return en(c) ? "SMTP server" : "送信サーバー (SMTP)"; }
    static String smtpPort(Context c) { return en(c) ? "SMTP port" : "SMTPポート"; }
    static String smtpSsl(Context c)  { return en(c) ? "Use SSL for SMTP" : "SMTPでSSLを使う"; }
    static String imapHost(Context c) { return en(c) ? "IMAP server" : "受信サーバー (IMAP)"; }
    static String imapPort(Context c) { return en(c) ? "IMAP port" : "IMAPポート"; }
    static String imapSsl(Context c)  { return en(c) ? "Use SSL for IMAP" : "IMAPでSSLを使う"; }
    static String presetChoose(Context c) { return en(c) ? "Choose a preset" : "プリセットから選ぶ"; }
    static String presetTitle(Context c) { return en(c) ? "Provider presets" : "メール会社のプリセット"; }
    static String[] presetNames() {
        return new String[]{"Gmail", "Outlook", "Yahoo! Mail", "iCloud"};
    }
    static String enterHost(Context c) {
        return en(c) ? "Enter the SMTP / IMAP host names"
                     : "送受信サーバーのホスト名を入れてね";
    }
    static String save(Context c)      { return en(c) ? "Save" : "保存"; }
    static String saved(Context c)     { return en(c) ? "Saved" : "保存したよ"; }
    static String passSaveFail(Context c) { return en(c) ? "Couldn't save the password"
                                                         : "パスワードを保存できなかった"; }
    static String note(Context c) {
        return en(c) ? "Your password is stored only inside this app on this device."
                     : "パスワードはこの端末のアプリの中だけに保存されます。";
    }
}
