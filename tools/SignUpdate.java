import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.spec.*;
import java.util.Base64;

/**
 * Assina o aviso de actualização do Windows com a chave do Seeky (ver tools/sign_update.py e UpdateManifest.java).
 * Uso: java tools/SignUpdate.java <ficheiro da chave> <alias> <dados> ; a palavra-passe vem de SEEKY_SIGN_PASSWORD.
 * Escreve duas linhas: a chave pública (SPKI) e a assinatura, em base64. Nunca escreve a chave nem a palavra-passe.
 */
public class SignUpdate {
    public static void main(String[] a) throws Exception {
        char[] word = System.getenv("SEEKY_SIGN_PASSWORD").toCharArray();
        KeyStore store = KeyStore.getInstance(new File(a[0]), word);
        PrivateKey key = (PrivateKey) store.getKey(a[1], word); X509Certificate cert = (X509Certificate) store.getCertificate(a[1]);
        byte[] prefix = "SEEKY-UPDATE-MANIFEST\n1\n".getBytes(StandardCharsets.US_ASCII), data = Files.readAllBytes(Paths.get(a[2]));
        PSSParameterSpec how = new PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1);
        Signature s = Signature.getInstance("RSASSA-PSS"); s.setParameter(how); s.initSign(key); s.update(prefix); s.update(data); byte[] out = s.sign();
        Signature v = Signature.getInstance("RSASSA-PSS"); v.setParameter(how); v.initVerify(cert.getPublicKey()); v.update(prefix); v.update(data);
        if (!v.verify(out)) throw new SignatureException("a assinatura não confere");
        System.out.println(Base64.getEncoder().encodeToString(cert.getPublicKey().getEncoded()));
        System.out.println(Base64.getEncoder().encodeToString(out));
    }
}
