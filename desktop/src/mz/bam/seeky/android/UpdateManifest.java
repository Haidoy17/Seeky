package mz.bam.seeky.android;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import org.json.*;

/**
 * 5.108 (SEG-01) · The signed notice of a new version for Windows, entrega/windows/update.json:
 *
 * <pre>{"format":"seeky-update-1","payload":"<base64>","signatures":[{"key":"seeky-2026","signature":"<base64>"}]}</pre>
 *
 * The signature covers the exact bytes of the payload after a fixed prefix, so no canonical JSON is needed and the
 * signature cannot be used for anything else. Nothing of the payload (address, hash, notes) is used before the
 * signature is right. The algorithm belongs to the key kept here, never to what the file says. Only public keys are
 * here; the private one lives in the GitHub secrets, the same that signs the Android application.
 *
 * <p>Changing the key: a version signed by the old key brings the new one in {@link #KEYS}; the following versions are
 * signed by both for a while, and a later one takes the old key out.
 */
final class UpdateManifest {
    static final String FORMAT = "seeky-update-1", PREFIX = "SEEKY-UPDATE-MANIFEST\n1\n", APP = "mz.bam.seeky.desktop", PLATFORM = "windows-x64";
    static final String BASE = "https://raw.githubusercontent.com/Haidoy17/Seeky/main/entrega/windows/", URL = BASE + "update.json";
    static final long MAX_PACKAGE = 200L << 20;
    static final class Key { final String algorithm; final PublicKey key; Key(String algorithm, PublicKey key) { this.algorithm = algorithm; this.key = key; } }
    static final String SEEKY_2026 = "MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEArux4RzkZye9D3e/lOAmVossjhaurO0ZTrsJlRYukDIQ/PVcJLN1DggCJpdHO1YgsSQprJjWMGENG"
            + "J1sFP5iaG1sJLb2XT0+a16EGGs52i93YjLCLoaeH9x4uXSJJtw3Z8trOyS4PuyabqV2RpOIaSgZlhjAazhK0N5Vy4fV8u7Ve9Z4UQ05yEFujICJEQsXFVEKv"
            + "hPZI3KWKA1i1kJDsozFgr3esE7bbYKpnMgc9HPqDarGhCW8aoPtBJ9HJ41J8EOOx/Fn3JbB2kBxT7fS3V+22MtZ9PBWbTEuIwn9EyDtqXzkvb9WU6qmo8s3v"
            + "iSSIVVQ/MT7utSfF2mj59J//EE1JzmWbDI9TChealTiC5swWgQE+87RCdJHcPHu7kKrRJCobmM+iIc4J3+alGAkFvqTPXjthHPaZcHxadrIfPmSTcdWV+SRU"
            + "5hl93tNRkakyDUIKFdoW/5/Xd/WFJPHb7qlp/JJjiYd/7EoxrQzXVrHxN1QIUyZxEW6Xz8xbqr52G4XzQTBa2n5bmTgwxq6cQszopp1GmoAtid71DdV7G0nu"
            + "8UUbQq76kSwoFNmnVXMqd59qoRJN9n9bMZ6Qc0oUL2+N1qN0LM+zYFwhuBmrsa9todOy8MOGG0YyOg7xrv5522J2+VLaf92VwQm/Zz73ZV0LVoCDzbEQYUFU"
            + "39bnp4sCAwEAAQ==";
    static final Map<String, Key> KEYS = keys();
    private static Map<String, Key> keys() {
        try { return Collections.singletonMap("seeky-2026", new Key("RSASSA-PSS", KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(SEEKY_2026))))); }
        catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    final long code, bytes; final String name, url, sha256, notes, issued; final byte[] source;
    private UpdateManifest(JSONObject p, byte[] source) throws IOException {
        this.source = source; code = p.optLong("versionCode"); bytes = p.optLong("bytes"); name = p.optString("versionName"); url = p.optString("package"); sha256 = p.optString("sha256"); notes = clean(p.optString("notes")); issued = p.optString("issued");
        if (p.optInt("schema") != 1) throw refused("é de uma versão mais recente do Seeky");
        if (!APP.equals(p.optString("app"))) throw refused("é de outra aplicação");
        if (!PLATFORM.equals(p.optString("platform"))) throw refused("é de outro sistema");
        if (code <= 0 || !name.matches("[0-9]{1,4}(\\.[0-9]{1,4}){1,3}") || !sha256.matches("[0-9a-f]{64}") || bytes <= 0 || bytes > MAX_PACKAGE || !url.equals(BASE + "Seeky-Desktop-" + name + "-app.zip")) throw refused("tem dados inválidos");
    }
    static IOException refused(String why) { return new IOException("O aviso de actualização " + why + ". Nada foi instalado."); }
    static String clean(String s) { String t = s.replaceAll("[\\p{Cntrl}&&[^\n]]", ""); return t.length() > 2000 ? t.substring(0, 2000) : t; }

    /** Checks who signed and then what it says. */
    static UpdateManifest verify(byte[] file, Map<String, Key> keys) throws IOException {
        if (file.length > 65536) throw refused("é demasiado grande");
        byte[] payload = null; boolean good = false;
        try {
            JSONObject root = new JSONObject(new String(file, StandardCharsets.UTF_8));
            if (!FORMAT.equals(root.optString("format"))) throw refused("não está assinado");
            payload = Base64.getDecoder().decode(root.getString("payload")); JSONArray all = root.getJSONArray("signatures"); if (all.length() > 4) throw refused("tem assinaturas a mais");
            for (int i = 0; i < all.length() && !good; i++) {
                Key k = keys.get(all.getJSONObject(i).optString("key")); if (k == null) continue;
                Signature s = signature(k.algorithm); s.initVerify(k.key); s.update(PREFIX.getBytes(StandardCharsets.US_ASCII)); s.update(payload);
                try { good = s.verify(Base64.getDecoder().decode(all.getJSONObject(i).optString("signature"))); } catch (SignatureException bad) { good = false; }
            }
        } catch (JSONException | IllegalArgumentException e) { throw refused("não está assinado"); } catch (GeneralSecurityException e) { throw new IOException("Não foi possível confirmar a assinatura da actualização.", e); }
        if (!good) throw refused("não tem a assinatura do Seeky");
        try { return new UpdateManifest(new JSONObject(new String(payload, StandardCharsets.UTF_8)), file); } catch (JSONException e) { throw refused("tem dados inválidos"); }
    }
    static Signature signature(String algorithm) throws GeneralSecurityException {
        Signature s = Signature.getInstance(algorithm);
        if (algorithm.equals("RSASSA-PSS")) s.setParameter(new PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1)); else if (!algorithm.equals("Ed25519")) throw new NoSuchAlgorithmException(algorithm);
        return s;
    }
}
