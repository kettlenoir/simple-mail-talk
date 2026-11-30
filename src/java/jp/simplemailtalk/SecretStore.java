package jp.simplemailtalk;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Stores the mail password encrypted with an Android Keystore key
 * (AES/GCM). Falls back to migrating a legacy plaintext "pass" entry.
 * Never throws: on any failure the password reads as empty and the
 * user is asked to enter it again in Settings.
 */
public class SecretStore {

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "simplemailtalk_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String KEY_ENC = "pass_enc";
    private static final String KEY_PLAIN = "pass";
    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(ALIAS)) {
            try {
                SecretKey key = (SecretKey) ks.getKey(ALIAS, null);
                if (key != null) {
                    return key;
                }
            } catch (Exception invalidated) {
                // Key was invalidated (e.g. lock screen changed): drop it
                // and fall through to create a fresh one.
                try {
                    ks.deleteEntry(ALIAS);
                } catch (Exception ignored) {
                }
            }
        }
        KeyGenerator kg = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }

    private static String encrypt(String plain) throws Exception {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] iv = cipher.getIV();
        byte[] ct = cipher.doFinal((plain != null ? plain : "")
                .getBytes(StandardCharsets.UTF_8));
        byte[] out = new byte[iv.length + ct.length];
        System.arraycopy(iv, 0, out, 0, iv.length);
        System.arraycopy(ct, 0, out, iv.length, ct.length);
        return Base64.encodeToString(out, Base64.NO_WRAP);
    }

    private static String decrypt(String encoded) throws Exception {
        byte[] data = Base64.decode(encoded, Base64.NO_WRAP);
        if (data.length < IV_LEN) {
            return "";
        }
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(),
                new GCMParameterSpec(TAG_BITS, data, 0, IV_LEN));
        byte[] plain = cipher.doFinal(data, IV_LEN, data.length - IV_LEN);
        return new String(plain, StandardCharsets.UTF_8);
    }

    public static synchronized String get(SharedPreferences prefs) {
        String enc = prefs.getString(KEY_ENC, null);
        if (enc != null) {
            try {
                return decrypt(enc);
            } catch (Exception e) {
                return "";
            }
        }
        String legacy = prefs.getString(KEY_PLAIN, null);
        if (legacy != null) {
            put(prefs, legacy);
            return legacy;
        }
        return "";
    }

    /** Returns true when the password was actually stored. */
    public static synchronized boolean put(SharedPreferences prefs, String value) {
        try {
            String enc = encrypt(value);
            prefs.edit()
                    .putString(KEY_ENC, enc)
                    .remove(KEY_PLAIN)
                    .apply();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
