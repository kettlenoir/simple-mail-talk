package jp.simplemailtalk;

import android.content.Context;
import android.content.SharedPreferences;

import com.sun.mail.imap.IMAPFolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import javax.mail.Address;
import javax.mail.BodyPart;
import javax.mail.FetchProfile;
import javax.mail.Folder;
import javax.mail.Message;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Store;
import javax.mail.Transport;
import javax.mail.UIDFolder;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

public class Mailer {

    public static final String SUBJECT = "SimpleMailTalk";
    public static final String PREFS = "mail_settings";

    private final SharedPreferences prefs;
    private final String recipient;
    private final String email;
    private final String pass;
    private final String smtpHost;
    private final int smtpPort;
    private final boolean smtpSsl;
    private final String imapHost;
    private final int imapPort;
    private final boolean imapSsl;

    public static class Incoming {
        public long uid;
        public String body;
        public long ts;
    }

    public static class FetchResult {
        public final List<Incoming> messages;
        public final boolean validityChanged;
        public final long uidValidity;
        public final long seenUid;

        public FetchResult(List<Incoming> messages, boolean validityChanged,
                           long uidValidity, long seenUid) {
            this.messages = messages;
            this.validityChanged = validityChanged;
            this.uidValidity = uidValidity;
            this.seenUid = seenUid;
        }
    }

    /** Persist fetch watermarks after the caller has stored the messages. */
    public static void saveFetchState(Context c, long uidValidity, long seenUid) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("imap_uidvalidity", uidValidity)
                .putLong("imap_seen_uid", seenUid)
                .apply();
    }

    private Mailer(SharedPreferences p) {
        prefs = p;
        recipient = p.getString("to_address", "");
        email = p.getString("email", "");
        pass = SecretStore.get(p);
        smtpHost = p.getString("smtp_host", "");
        smtpPort = p.getInt("smtp_port", 465);
        smtpSsl = p.getBoolean("smtp_ssl", true);
        imapHost = p.getString("imap_host", "");
        imapPort = p.getInt("imap_port", 993);
        imapSsl = p.getBoolean("imap_ssl", true);
    }

    public static Mailer from(Context c) {
        return new Mailer(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE));
    }

    public static boolean configured(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return !p.getString("to_address", "").isEmpty()
                && !p.getString("email", "").isEmpty()
                && !SecretStore.get(p).isEmpty()
                && !p.getString("smtp_host", "").isEmpty()
                && !p.getString("imap_host", "").isEmpty();
    }

    private Session smtpSession() {
        Properties props = new Properties();
        props.put("mail.smtp.host", smtpHost);
        props.put("mail.smtp.port", String.valueOf(smtpPort));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.ssl.checkserveridentity", "true");
        if (smtpSsl) {
            props.put("mail.smtp.ssl.enable", "true");
        } else {
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.starttls.required", "true");
        }
        props.put("mail.smtp.connectiontimeout", "15000");
        props.put("mail.smtp.timeout", "20000");
        return Session.getInstance(props, new javax.mail.Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(email, pass);
            }
        });
    }

    public void send(String body) throws Exception {
        Session session = smtpSession();
        MimeMessage msg = new MimeMessage(session);
        msg.setFrom(new InternetAddress(email));
        msg.setRecipient(Message.RecipientType.TO, new InternetAddress(recipient));
        msg.setSubject(SUBJECT, "UTF-8");
        msg.setText(body, "UTF-8");
        Transport.send(msg);
    }

    /** Fetch messages from the correspondent newer than lastUid. Oldest first. */
    public FetchResult fetch(long lastUid) throws Exception {
        List<Incoming> out = new ArrayList<>();
        boolean validityChanged = false;
        long uidValidity = 0;
        long maxScanned = 0;
        Properties props = new Properties();
        String proto = imapSsl ? "imaps" : "imap";
        props.put("mail.store.protocol", proto);
        props.put("mail." + proto + ".host", imapHost);
        props.put("mail." + proto + ".port", String.valueOf(imapPort));
        props.put("mail." + proto + ".connectiontimeout", "15000");
        props.put("mail." + proto + ".timeout", "20000");
        props.put("mail." + proto + ".ssl.checkserveridentity", "true");
        if (!imapSsl) {
            props.put("mail.imap.starttls.enable", "true");
            props.put("mail.imap.starttls.required", "true");
        }
        Session session = Session.getInstance(props);
        Store store = session.getStore(proto);
        store.connect(imapHost, email, pass);
        try {
            IMAPFolder inbox = (IMAPFolder) store.getFolder("INBOX");
            inbox.open(Folder.READ_ONLY);
            try {
                uidValidity = inbox.getUIDValidity();
                long savedValidity = prefs.getLong("imap_uidvalidity", 0);
                if (savedValidity != 0 && savedValidity != uidValidity) {
                    validityChanged = true;
                    lastUid = 0;
                }
                long startAfter = validityChanged ? 0
                        : Math.max(lastUid, prefs.getLong("imap_seen_uid", 0));
                maxScanned = startAfter;
                Message[] msgs = inbox.getMessagesByUID(startAfter + 1, UIDFolder.LASTUID);
                if (msgs == null) {
                    msgs = new Message[0];
                }
                if (msgs.length > 0) {
                    FetchProfile fp = new FetchProfile();
                    fp.add(FetchProfile.Item.ENVELOPE);
                    inbox.fetch(msgs, fp);
                }
                for (Message m : msgs) {
                    long uid = inbox.getUID(m);
                    if (uid > maxScanned) {
                        maxScanned = uid;
                    }
                    if (uid <= lastUid) {
                        continue;
                    }
                    if (!isFromMuse(m)) {
                        continue;
                    }
                    Incoming in = new Incoming();
                    in.uid = uid;
                    in.body = extractText(m);
                    in.ts = m.getSentDate() != null ? m.getSentDate().getTime()
                            : System.currentTimeMillis();
                    if (in.body != null && !in.body.trim().isEmpty()) {
                        out.add(in);
                    }
                }
            } finally {
                inbox.close(false);
            }
        } finally {
            store.close();
        }
        return new FetchResult(out, validityChanged, uidValidity, maxScanned);
    }

    private boolean isFromMuse(Message m) throws Exception {
        Address[] from = m.getFrom();
        if (from == null) {
            return false;
        }
        String want = recipient.trim().toLowerCase();
        for (Address a : from) {
            if (a instanceof InternetAddress) {
                String addr = ((InternetAddress) a).getAddress();
                if (addr != null && addr.trim().toLowerCase().equals(want)) {
                    return true;
                }
            } else if (a.toString().toLowerCase().contains(want)) {
                return true;
            }
        }
        return false;
    }

    private String extractText(Message m) throws Exception {
        Object content = m.getContent();
        if (content instanceof String) {
            return (String) content;
        }
        if (content instanceof Multipart) {
            Multipart mp = (Multipart) content;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < mp.getCount(); i++) {
                BodyPart part = mp.getBodyPart(i);
                Object pc = part.getContent();
                if (pc instanceof String && part.getContentType().toLowerCase()
                        .startsWith("text/plain")) {
                    sb.append((String) pc);
                } else if (pc instanceof Multipart) {
                    for (int j = 0; j < ((Multipart) pc).getCount(); j++) {
                        BodyPart sub = ((Multipart) pc).getBodyPart(j);
                        Object sc = sub.getContent();
                        if (sc instanceof String && sub.getContentType().toLowerCase()
                                .startsWith("text/plain")) {
                            sb.append((String) sc);
                        }
                    }
                }
            }
            return sb.toString();
        }
        return "";
    }
}
