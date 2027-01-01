package mz.bam.seeky.android;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** 5.108 (SEG-01) · Self-test of the signed updates, with a key made for the test. Runs inside the folder of the self-test. */
final class DeskUpdatesTest {
    private DeskUpdatesTest() {}
    interface Work { void run() throws Exception; }
    static boolean refused(Work w) { try { w.run(); return false; } catch (IOException e) { return true; } catch (Exception e) { System.out.println("  " + e); return false; } }
    static byte[] sign(PrivateKey key, String algorithm, String id, byte[] payload, String prefix) throws Exception {
        Signature s = UpdateManifest.signature(algorithm); s.initSign(key); s.update(prefix.getBytes(StandardCharsets.US_ASCII)); s.update(payload);
        return new JSONObject().put("format", UpdateManifest.FORMAT).put("payload", Base64.getEncoder().encodeToString(payload)).put("signatures", new JSONArray().put(new JSONObject().put("key", id).put("signature", Base64.getEncoder().encodeToString(s.sign())))).toString().getBytes(StandardCharsets.UTF_8);
    }
    static JSONObject payload(String name, long code, File zip) throws Exception { return new JSONObject().put("schema", 1).put("app", UpdateManifest.APP).put("platform", UpdateManifest.PLATFORM).put("versionCode", code).put("versionName", name).put("package", UpdateManifest.BASE + "Seeky-Desktop-" + name + "-app.zip").put("sha256", DeskUpdates.sha(zip)).put("bytes", zip.length()).put("notes", "Notas"); }
    static File zip(File dir, String file, String... entries) throws IOException { File f = new File(dir, file); try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) { for (String e : entries) { z.putNextEntry(new ZipEntry(e)); z.write(("conteúdo de " + e + " em " + file).getBytes(StandardCharsets.UTF_8)); z.closeEntry(); } } return f; }

    static void run() throws Exception {
        if (System.getProperty("seeky.home") == null) throw new IllegalStateException("Este teste só corre numa pasta de teste.");
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); KeyPair rsa = g.generateKeyPair(), other = g.generateKeyPair(); KeyPair ed = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        Map<String, UpdateManifest.Key> keys = new HashMap<>(); keys.put("teste", new UpdateManifest.Key("RSASSA-PSS", rsa.getPublic())); keys.put("seguinte", new UpdateManifest.Key("Ed25519", ed.getPublic()));
        File work = Files.createTempDirectory("seeky-actualizar").toFile(); String p = UpdateManifest.PREFIX;
        try {
            File one = zip(work, "9.1.0", "seeky-desktop.jar", "outra.jar"); JSONObject good = payload("9.1.0", 9010000, one); byte[] bytes = good.toString().getBytes(StandardCharsets.UTF_8), file = sign(rsa.getPrivate(), "RSASSA-PSS", "teste", bytes, p);
            UpdateManifest m = UpdateManifest.verify(file, keys); boolean ok = m.code == 9010000 && m.name.equals("9.1.0") && UpdateManifest.verify(sign(ed.getPrivate(), "Ed25519", "seguinte", bytes, p), keys).name.equals("9.1.0");
            DeskSelfTest.check(ok && UpdateManifest.KEYS.get("seeky-2026").key.getAlgorithm().equals("RSA"), "actualização assinada: aceite com a chave certa, também com a chave seguinte");

            JSONObject changed = new JSONObject(new String(file, StandardCharsets.UTF_8)); changed.put("payload", Base64.getEncoder().encodeToString(new JSONObject(good.toString()).put("sha256", "0".repeat(64)).toString().getBytes(StandardCharsets.UTF_8)));
            boolean bad = refused(() -> UpdateManifest.verify(changed.toString().getBytes(StandardCharsets.UTF_8), keys));
            bad &= refused(() -> UpdateManifest.verify(sign(other.getPrivate(), "RSASSA-PSS", "teste", bytes, p), keys)) & refused(() -> UpdateManifest.verify(sign(rsa.getPrivate(), "RSASSA-PSS", "desconhecida", bytes, p), keys)) & refused(() -> UpdateManifest.verify(sign(rsa.getPrivate(), "RSASSA-PSS", "seguinte", bytes, p), keys));
            bad &= refused(() -> UpdateManifest.verify(sign(rsa.getPrivate(), "RSASSA-PSS", "teste", bytes, ""), keys)) & refused(() -> UpdateManifest.verify(bytes, keys)) & refused(() -> UpdateManifest.verify("não é JSON".getBytes(StandardCharsets.UTF_8), keys)) & refused(() -> UpdateManifest.verify(new byte[70000], keys));
            bad &= refused(() -> UpdateManifest.verify(new JSONObject(new String(file, StandardCharsets.UTF_8)).put("signatures", new JSONArray()).toString().getBytes(StandardCharsets.UTF_8), keys)) & refused(() -> UpdateManifest.verify(file, UpdateManifest.KEYS));
            DeskSelfTest.check(bad, "actualização recusada: alterada, sem assinatura, de outra chave ou de outro algoritmo");

            boolean invalid = true; Object[][] wrong = {{"schema", 2}, {"app", "outra"}, {"platform", "linux"}, {"versionCode", 0}, {"versionName", "../x"}, {"package", "https://exemplo.org/Seeky-Desktop-9.1.0-app.zip"}, {"package", "http://raw.githubusercontent.com/Haidoy17/Seeky/main/entrega/windows/Seeky-Desktop-9.1.0-app.zip"}, {"sha256", "abc"}, {"bytes", 0}, {"bytes", 300L << 20}};
            for (Object[] w : wrong) { byte[] b = new JSONObject(good.toString()).put((String) w[0], w[1]).toString().getBytes(StandardCharsets.UTF_8); boolean r = refused(() -> UpdateManifest.verify(sign(rsa.getPrivate(), "RSASSA-PSS", "teste", b, p), keys)); if (!r) System.out.println("  aceite: " + w[0] + "=" + w[1]); invalid &= r; }
            DeskSelfTest.check(invalid, "actualização recusada: outra aplicação, outro sistema, outro endereço ou tamanho impossível");

            File first = DeskUpdates.install(m, one, null, () -> false); File two = zip(work, "9.2.0", "seeky-desktop.jar", "nova.jar"); UpdateManifest m2 = UpdateManifest.verify(sign(rsa.getPrivate(), "RSASSA-PSS", "teste", payload("9.2.0", 9020000, two).toString().getBytes(StandardCharsets.UTF_8), p), keys);
            File swapped = zip(work, "trocado", "seeky-desktop.jar"); boolean kept = refused(() -> DeskUpdates.install(m2, swapped, null, () -> false)) & refused(() -> DeskUpdates.install(m2, two, null, () -> true)) && DeskUpdates.text("current.txt").equals("9.1.0") && !new File(DeskUpdates.apps(), "9.2.0").exists() && !new File(DeskUpdates.apps(), "9.2.0.partial").exists();
            for (String name : new String[]{"../fora.jar", "/raiz.jar", "a\\b.jar", "C:x.jar", "nul.jar", ".escondido", "a/../../x.jar"}) { File evil = zip(work, "mau", "seeky-desktop.jar", name); kept &= refused(() -> DeskUpdates.unpack(evil, new File(work, "destino-" + UUID.randomUUID()), null, () -> false)); }
            File twice = zip(work, "duas", "seeky-desktop.jar", "a.jar", "A.jar"); kept &= refused(() -> DeskUpdates.unpack(twice, new File(work, "destino-d"), null, () -> false)) && !new File(work.getParentFile(), "fora.jar").exists();
            DeskSelfTest.check(kept, "actualização: pacote trocado, cancelado ou com caminhos estranhos não mexe na versão em uso");

            File second = DeskUpdates.install(m2, two, null, () -> false); boolean back = DeskUpdates.text("current.txt").equals("9.2.0") && DeskUpdates.text("anterior.txt").equals("9.1.0") && DeskUpdates.complete(second, true);
            back &= !DeskUpdates.guard(second) & !DeskUpdates.guard(second) & !DeskUpdates.guard(second) && DeskUpdates.guard(second) && DeskUpdates.text("current.txt").equals("9.1.0") && DeskUpdates.text("recusada.txt").equals("9.2.0");
            DeskUpdates.write("current.txt", "9.2.0"); Files.write(new File(second, "nova.jar").toPath(), new byte[]{1}); back &= DeskUpdates.guard(second) && DeskUpdates.text("current.txt").equals("9.1.0");
            Files.write(new File(first, "outra.jar").toPath(), new byte[]{1}); DeskUpdates.write("current.txt", "9.2.0"); back &= DeskUpdates.guard(second) && DeskUpdates.text("current.txt").isEmpty();
            DeskSelfTest.check(back, "actualização: uma versão que não abre dá o lugar à anterior, e depois à do instalador");
            new File(DeskUpdates.apps(), "9.0.1").mkdirs(); Files.write(new File(DeskUpdates.apps(), "9.0.1/seeky-desktop.jar").toPath(), new byte[]{1}); new File(DeskUpdates.apps(), "minhas coisas").mkdirs(); DeskUpdates.write("current.txt", "9.2.0"); DeskUpdates.tidy("9.2.0");
            DeskSelfTest.check(!new File(DeskUpdates.apps(), "9.0.1").exists() && first.exists() && second.exists() && new File(DeskUpdates.apps(), "minhas coisas").exists(), "actualização: limpa as versões antigas e guarda a anterior");
        } finally { DeskUpdates.deleteTree(work); DeskUpdates.deleteTree(DeskUpdates.apps()); }
    }
}
