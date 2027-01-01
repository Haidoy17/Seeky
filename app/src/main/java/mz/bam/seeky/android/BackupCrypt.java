package mz.bam.seeky.android;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

/**
 * 5.108 · The protected copy (SEG-04): the whole ZIP goes inside an authenticated file, encrypted with a key taken from
 * the person's password.
 *
 * <pre>
 * header  "SEEKYBK" | version 1 | Argon2id memory (KiB, int) | passes (int) | lanes (int) | salt 16 | nonce prefix 7
 * blocks  AES-256-GCM of 64 KiB of the copy (the last one may be shorter), each with its 16-byte tag
 * nonce   prefix 7 | block number (int) | 1 in the last block, 0 in the others       (the STREAM construction)
 * AAD     the whole header
 * </pre>
 *
 * A block moved, repeated, changed or missing (also at the end) fails; nothing of a block is given out before its tag is
 * right. Argon2id comes from Bouncy Castle and AES-GCM from Android. Without the password the copy cannot be opened.
 */
final class BackupCrypt {
    private BackupCrypt() {}
    static final byte[] MAGIC = "SEEKYBK".getBytes(StandardCharsets.US_ASCII);
    static final int VERSION = 1, BLOCK = 65536, TAG = 16, SALT = 16, PREFIX = 7, HEADER = 7 + 1 + 12 + SALT + PREFIX, MINIMUM = 8, MAXIMUM = 256;
    /** What a phone with little memory manages in a few seconds; above the OWASP minimum (19 MiB, 2 passes). */
    static final int MEMORY = 32768, PASSES = 3, LANES = 1;
    static final String WRONG = "A palavra-passe não está certa ou a cópia foi alterada.";

    /** Why a password cannot be used, or "" when it can. */
    static String problem(char[] password) {
        if (password == null || password.length < MINIMUM) return "Use pelo menos 8 caracteres.";
        if (password.length > MAXIMUM) return "A palavra-passe é demasiado longa.";
        boolean same = true; for (char x : password) same &= x == password[0]; return same ? "Use caracteres diferentes." : "";
    }
    static boolean encrypted(byte[] start) { return start != null && start.length >= MAGIC.length && Arrays.equals(Arrays.copyOf(start, MAGIC.length), MAGIC); }

    private static byte[] key(char[] password, byte[] salt, int memory, int passes, int lanes) throws IOException {
        if (memory < 8192 || memory > 65536 || passes < 1 || passes > 10 || lanes < 1 || lanes > 4) throw new IOException("Cópia protegida incompatível.");
        // the same password typed on another keyboard gives the same bytes
        byte[] secret = Normalizer.normalize(new String(password), Normalizer.Form.NFKC).getBytes(StandardCharsets.UTF_8), out = new byte[32];
        Argon2BytesGenerator g = new Argon2BytesGenerator();
        g.init(new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withVersion(Argon2Parameters.ARGON2_VERSION_13).withMemoryAsKB(memory).withIterations(passes).withParallelism(lanes).withSalt(salt).build());
        g.generateBytes(secret, out); Arrays.fill(secret, (byte) 0); return out;
    }
    private static Cipher cipher(int mode, SecretKeySpec key, byte[] prefix, int block, boolean last, byte[] header) throws GeneralSecurityException {
        byte[] nonce = ByteBuffer.allocate(12).put(prefix).putInt(block).put((byte) (last ? 1 : 0)).array();
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(mode, key, new GCMParameterSpec(TAG * 8, nonce)); c.updateAAD(header); return c;
    }

    static OutputStream output(OutputStream to, char[] password) throws IOException { return new Out(to, password); }
    private static final class Out extends OutputStream {
        final OutputStream to; final byte[] header, prefix = new byte[PREFIX], buffer = new byte[BLOCK]; final SecretKeySpec key; int count, block; boolean closed;
        Out(OutputStream to, char[] password) throws IOException {
            String bad = problem(password); if (!bad.isEmpty()) throw new IOException(bad);
            this.to = to; byte[] salt = new byte[SALT]; SecureRandom random = new SecureRandom(); random.nextBytes(salt); random.nextBytes(prefix);
            header = ByteBuffer.allocate(HEADER).put(MAGIC).put((byte) VERSION).putInt(MEMORY).putInt(PASSES).putInt(LANES).put(salt).put(prefix).array();
            byte[] raw = key(password, salt, MEMORY, PASSES, LANES); key = new SecretKeySpec(raw, "AES"); Arrays.fill(raw, (byte) 0); to.write(header);
        }
        @Override public void write(int b) throws IOException { write(new byte[]{(byte) b}, 0, 1); }
        @Override public void write(byte[] b, int at, int length) throws IOException {
            if (closed) throw new IOException("Cópia já terminada.");
            while (length > 0) { if (count == BLOCK) seal(false); int n = Math.min(length, BLOCK - count); System.arraycopy(b, at, buffer, count, n); count += n; at += n; length -= n; }
        }
        private void seal(boolean last) throws IOException {
            if (block == Integer.MAX_VALUE) throw new IOException("Cópia demasiado grande.");
            try { to.write(cipher(Cipher.ENCRYPT_MODE, key, prefix, block, last, header).doFinal(buffer, 0, count)); } catch (GeneralSecurityException e) { throw new IOException("Não foi possível cifrar a cópia.", e); }
            block++; count = 0;
        }
        @Override public void flush() throws IOException { to.flush(); }
        /** Writes the last block: without it the copy is refused, so a copy cut short never passes for a whole one. */
        @Override public void close() throws IOException { if (closed) return; closed = true; try { seal(true); to.flush(); } finally { Arrays.fill(buffer, (byte) 0); to.close(); } }
    }

    /** Opens a protected copy into {@code to}. {@code to} is only to be used when this returns without an exception. */
    static long open(InputStream from, OutputStream to, char[] password, long limit, java.util.function.BooleanSupplier cancelled) throws IOException {
        DataInputStream in = new DataInputStream(from); byte[] header = new byte[HEADER];
        try { in.readFully(header); } catch (EOFException e) { throw new IOException("A cópia está incompleta."); }
        ByteBuffer h = ByteBuffer.wrap(header); byte[] magic = new byte[MAGIC.length], salt = new byte[SALT], prefix = new byte[PREFIX]; h.get(magic);
        if (!Arrays.equals(magic, MAGIC)) throw new IOException("Esta não é uma cópia protegida do Seeky."); if (h.get() != VERSION) throw new IOException("Esta cópia foi feita por uma versão mais recente do Seeky.");
        int memory = h.getInt(), passes = h.getInt(), lanes = h.getInt(); h.get(salt); h.get(prefix);
        byte[] raw = key(password, salt, memory, passes, lanes); SecretKeySpec key = new SecretKeySpec(raw, "AES"); Arrays.fill(raw, (byte) 0);
        byte[] current = new byte[BLOCK + TAG], next = new byte[BLOCK + TAG]; int have = fill(in, current); long total = 0;
        for (int block = 0; ; block++) {
            if (cancelled.getAsBoolean()) throw new InterruptedIOException();
            int after = have == current.length ? fill(in, next) : 0; boolean last = after == 0; if (have < TAG) throw new IOException(block == 0 ? WRONG : "A cópia está incompleta.");
            byte[] plain; try { plain = cipher(Cipher.DECRYPT_MODE, key, prefix, block, last, header).doFinal(current, 0, have); } catch (GeneralSecurityException e) { throw new IOException(block == 0 ? WRONG : "A cópia está incompleta ou foi alterada.", e); }
            total += plain.length; if (total > limit) throw new IOException("Sem espaço para preparar esta recuperação."); to.write(plain); Arrays.fill(plain, (byte) 0);
            if (last) return total; if (block == Integer.MAX_VALUE - 1) throw new IOException("Cópia demasiado grande.");
            byte[] swap = current; current = next; next = swap; have = after;
        }
    }
    private static int fill(InputStream in, byte[] to) throws IOException { int n = 0; for (int r; n < to.length && (r = in.read(to, n, to.length - n)) != -1; ) n += r; return n; }
}
