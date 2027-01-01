package mz.bam.seeky.android;

import java.io.*;
import java.net.*;
import java.util.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** 5.108 (SEG-02, SEG-05): um código é para uma tentativa, e estranhos não ocupam o computador. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33)
public class Link5108Test {
    static final String PHONE = "aaaaaaaa-bbbb"; File dir; Link549Test.FakePc pc; SyncServer server;
    @Before public void before() throws Exception { dir = java.nio.file.Files.createTempDirectory("pc").toFile(); pc = new Link549Test.FakePc(dir) { @Override public synchronized void codeFailed() { } }; server = new SyncServer(pc, 0, 0); server.start(); }
    @After public void after() { server.close(); }
    /** A phone made by hand, that guesses the bits one by one; returns how many it got right before the answer was no. */
    int guess(int value) throws Exception {
        try (SyncWire.Channel ch = SyncClient.connect("127.0.0.1", server.port())) {
            java.security.KeyPair k = SyncWire.ephemeral(); byte[] pub = k.getPublic().getEncoded(); ch.plain(new JSONObject().put("op", "pair2").put("device", PHONE).put("epk", SyncWire.b64(pub)).toString()); JSONObject hi = new JSONObject(ch.plain()); if (hi.has("error")) return -1;
            byte[] t = SyncWire.sha(SyncWire.ascii("seeky-pair-2"), SyncWire.ascii(PHONE), pub, SyncWire.unb64(hi.getString("epk")), SyncWire.unb64(hi.getString("spk")));
            for (int i = 0; i < SyncWire.CODE_BITS; i++) { byte[] n = SyncWire.random(16); ch.plain(new JSONObject().put("c", SyncWire.b64(SyncWire.commit(n, "phone", i, SyncWire.bit(value, i), t))).toString()); ch.plain(); ch.plain(new JSONObject().put("n", SyncWire.b64(n)).toString()); if (new JSONObject(ch.plain()).has("error")) return i; } SyncWire.frame(ch.in); return SyncWire.CODE_BITS;
        }
    }
    @Test public void theSameCodeCannotBeFoundBitByBit() throws Exception {
        pc.code = "123456"; assertEquals("o primeiro bit errado pára tudo", 0, guess(123456 ^ 1)); assertEquals("o código deixou de servir, mesmo escrito certo", -1, guess(123456)); assertTrue(pc.tokens.isEmpty());
        pc.code = "222222"; assertEquals(SyncWire.CODE_BITS, guess(222222)); assertEquals(1, pc.tokens.size());
    }
    @Test public void fiveWrongCodesStopThePairing() throws Exception {
        for (int i = 0; i < 5; i++) { pc.code = "30000" + i; assertEquals(0, guess((300000 + i) ^ 1)); } pc.code = "400000"; assertEquals(-1, guess(400000));
    }
    @Test public void thePhoneDoesNotTypeAFailedCodeAgain() throws Exception {
        pc.code = "555555"; for (String code : new String[]{"777777", "777777"}) try { SyncClient.pair("127.0.0.1", server.port(), PHONE, "t", code); fail(); } catch (IOException e) { assertTrue(e.getMessage(), e.getMessage().contains("Código errado")); } assertEquals("a segunda nem chegou ao computador", 1, server.failures);
    }
    @Test public void strangersDoNotKeepTheComputerBusyNorItsMemory() throws Exception {
        List<Socket> quiet = new ArrayList<>(); try {
            for (int i = 0; i < SyncServer.STRANGERS; i++) quiet.add(new Socket("127.0.0.1", server.port())); Thread.sleep(200); try (Socket more = new Socket("127.0.0.1", server.port())) { more.setSoTimeout(3000); int got; try { got = more.getInputStream().read(); } catch (SocketException reset) { got = -1; } assertEquals("fechada logo", -1, got); }
        } finally { for (Socket s : quiet) s.close(); } Thread.sleep(300);
        try (Socket big = new Socket("127.0.0.1", server.port())) { big.setSoTimeout(3000); new DataOutputStream(big.getOutputStream()).writeInt(SyncWire.MAX_FRAME); int got; try { got = big.getInputStream().read(); } catch (SocketException reset) { got = -1; } assertEquals("uma mensagem enorme é recusada sem a esperar", -1, got); }
        Thread.sleep(200); assertEquals(SyncWire.CODE_BITS, guess(Integer.parseInt(pc.code))); assertTrue("fila com limite", server.pool.getQueue().remainingCapacity() <= SyncServer.LINE);
    }
}
