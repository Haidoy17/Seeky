package mz.bam.seeky.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * 5.108 · Passwords of the copies. The one typed for a copy or a recovery stays in memory only, until that task ends.
 * The one of the automatic copies (they run alone) is kept encrypted with a key that never leaves the phone's keystore.
 */
final class BackupPassword {
    private BackupPassword() {}
    private static final Map<String, char[]> JOBS = new HashMap<>();
    static synchronized void put(String job, char[] password) { clear(job); if (password != null && password.length > 0) JOBS.put(job, password.clone()); }
    static synchronized char[] get(String job) { char[] p = JOBS.get(job); return p == null ? null : p.clone(); }
    static synchronized void clear(String job) { char[] p = JOBS.remove(job); if (p != null) Arrays.fill(p, '\0'); }

    static final String ALIAS = "seeky-auto-backup-v1", KEY = "sealed";
    interface Keys { SecretKey get() throws Exception; }
    static Keys keys = () -> {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        if (!store.containsAlias(ALIAS)) { KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"); g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build()); g.generateKey(); }
        return (SecretKey) store.getKey(ALIAS, null);
    };
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("auto_backup_vault", 0); }
    static boolean automatic(Context c) { return prefs(c).contains(KEY); }
    static void saveAutomatic(Context c, char[] password) throws Exception {
        if (password == null || password.length == 0) { prefs(c).edit().clear().commit(); return; }
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding"); x.init(Cipher.ENCRYPT_MODE, keys.get()); x.updateAAD(ALIAS.getBytes(StandardCharsets.UTF_8));
        byte[] body = x.doFinal(new String(password).getBytes(StandardCharsets.UTF_8)), iv = x.getIV();
        if (!prefs(c).edit().putString(KEY, Base64.encodeToString(iv, Base64.NO_WRAP) + "." + Base64.encodeToString(body, Base64.NO_WRAP)).commit()) throw new java.io.IOException("Não foi possível guardar a palavra-passe.");
    }
    /** The password of the automatic copies, {@code null} when none was chosen; fails when it was chosen and cannot be read. */
    static char[] loadAutomatic(Context c) throws Exception {
        String v = prefs(c).getString(KEY, ""); if (v.isEmpty()) return null;
        try {
            int dot = v.indexOf('.'); Cipher x = Cipher.getInstance("AES/GCM/NoPadding"); x.init(Cipher.DECRYPT_MODE, keys.get(), new GCMParameterSpec(128, Base64.decode(v.substring(0, dot), Base64.NO_WRAP))); x.updateAAD(ALIAS.getBytes(StandardCharsets.UTF_8));
            return new String(x.doFinal(Base64.decode(v.substring(dot + 1), Base64.NO_WRAP)), StandardCharsets.UTF_8).toCharArray();
        } catch (Exception e) { throw new java.io.IOException("Escolha de novo a palavra-passe das cópias automáticas.", e); }
    }
}
