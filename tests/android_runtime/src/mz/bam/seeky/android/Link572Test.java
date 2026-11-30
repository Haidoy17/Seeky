package mz.bam.seeky.android;

import android.app.*;import java.io.*;import java.nio.file.Files;import java.util.*;import java.util.concurrent.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.*;import org.robolectric.shadows.*;
import static org.junit.Assert.*;import static org.robolectric.Shadows.shadowOf;

/** 5.72: files on their way are shown (progress on both sides), can be cancelled on the phone and stopped on the computer. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,application=Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class Link572Test {
    final Application app=RuntimeEnvironment.getApplication();
    static final class WatchedPc implements SyncServer.Host {
        final Link549Test.FakePc pc;final List<String> events=new CopyOnWriteArrayList<>();volatile boolean stopAll;
        WatchedPc(File dir){pc=new Link549Test.FakePc(dir);}
        public String id(){return pc.id();}public String name(){return pc.name();}public String code(){return pc.code();}public void codeUsed(){pc.codeUsed();}public void codeFailed(){}
        public byte[] token(String d){return pc.token(d);}public void paired(String d,String n,byte[] t){pc.paired(d,n,t);}public java.security.KeyPair identity()throws Exception{return pc.identity();}
        public SyncState.Changes apply(String d,SyncState p){return pc.apply(d,p);}public SyncState state(String d,long s){return pc.state(d,s);}public void synced(String d,String n,SyncState.Changes c){}
        public List<String[]> outbox(){return pc.outbox();}public File outboxFile(String id){return pc.outboxFile(id);}public void taken(String id){pc.taken(id);}public File incoming(String n){return pc.incoming(n);}public void received(File f,String d){}
        public void transfer(String key,String name,boolean toPhone,long done,long total,String device){events.add((toPhone?"up ":"down ")+name+" "+done+"/"+total);}
        public void transferEnded(String key,boolean ok,String why){events.add("end "+ok);}
        public boolean cancelled(String key){return stopAll;}
    }
    static final class Watch implements SyncClient.Watch {
        final List<String> seen=new ArrayList<>();int stopAfter=-1,calls;
        public void file(String n,boolean up,int i,int c,long s){seen.add("file "+n+" "+up+" "+i+"/"+c+" "+s);}
        public void at(long d,long t)throws IOException{calls++;if(stopAfter>=0&&calls>stopAfter)throw new IOException("Cancelado.");seen.add("at "+d+"/"+t);}
        public void end(String n,boolean ok){seen.add("end "+ok);}
    }
    @Test public void progressOnBothSidesCancelOnThePhoneAndStopOnTheComputer()throws Exception{
        WatchedPc pc=new WatchedPc(new File(app.getCacheDir(),"pc572"));SyncServer server=new SyncServer(pc,0,0);server.start();
        try{
            SyncClient.Computer c=SyncClient.pair("127.0.0.1",server.port(),PhoneSync.device(app),"Telemóvel","123456");
            byte[] data=new byte[1_000_000];new Random(3).nextBytes(data);
            Watch w=new Watch();
            String saved=SyncClient.send(c,PhoneSync.device(app),"Telemóvel","video.mp4",data.length,new ByteArrayInputStream(data),w,2,3);
            assertArrayEquals(data,Files.readAllBytes(new File(pc.pc.inbox,saved).toPath()));
            assertEquals("file video.mp4 true 2/3 1000000",w.seen.get(0));
            assertTrue("o telemóvel vê o progresso: "+w.seen,w.seen.contains("at 0/1000000")&&w.seen.contains("at 1000000/1000000")&&w.seen.size()>=5);
            assertEquals("end true",w.seen.get(w.seen.size()-1));
            Thread.sleep(200);
            assertTrue("o computador vê o progresso: "+pc.events,pc.events.contains("down video.mp4 0/1000000")&&pc.events.contains("down video.mp4 1000000/1000000")&&pc.events.contains("end true"));
            // Cancelar on the phone: the file stops and the computer does not keep a broken copy
            pc.events.clear();Watch stop=new Watch();stop.stopAfter=2;
            try{SyncClient.send(c,PhoneSync.device(app),"Telemóvel","grande.zip",data.length,new ByteArrayInputStream(data),stop,1,1);fail();}catch(IOException e){assertTrue(e.getMessage().contains("Cancelado"));}
            assertEquals("end false",stop.seen.get(stop.seen.size()-1));
            Thread.sleep(400);
            assertFalse("sem cópia partida no computador",new File(pc.pc.inbox,"grande.zip").exists()||new File(pc.pc.inbox,"grande.zip.parte").exists());
            assertTrue(pc.events.toString(),pc.events.contains("end false"));
            // Parar on the computer: a file waiting there stops coming
            Files.write(pc.pc.outbox.toPath(),data);pc.pc.queue.add(new String[]{"f9",pc.pc.outbox.getName(),""+data.length});
            assertEquals("o telemóvel vê que há um ficheiro à espera",1,SyncClient.waiting(c,PhoneSync.device(app),"Telemóvel"));
            pc.stopAll=true;Watch got=new Watch();
            try{PhoneSync.receive(app,c,got);fail();}catch(Exception expected){}
            Thread.sleep(300);
            assertTrue("parado no computador: "+pc.events,pc.events.contains("end false"));
            assertFalse(new File(PhoneSync.downloads(),pc.pc.outbox.getName()).exists());
        }finally{server.close();}
    }
    @Test public void theNotificationHasTheBarAndCancelar()throws Exception{
        TransferWatch w=new TransferWatch(app,null);
        w.file("foto.jpg",true,2,5,2_000_000);w.at(500_000,2_000_000);Thread.sleep(300);w.at(1_000_000,2_000_000);
        ShadowNotificationManager nm=shadowOf(app.getSystemService(NotificationManager.class));
        Notification n=nm.getNotification(TransferWatch.NOTE);assertNotNull(n);
        assertEquals("A enviar para o computador",n.extras.getCharSequence(Notification.EXTRA_TITLE).toString());
        assertEquals(1000,n.extras.getInt(Notification.EXTRA_PROGRESS_MAX));assertEquals(500,n.extras.getInt(Notification.EXTRA_PROGRESS));
        String big=n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString();assertTrue(big,big.contains("foto.jpg")&&big.contains("2 de 5")&&big.contains("50%"));
        assertEquals("Cancelar",n.actions[0].title.toString());
        // Cancelar in the notification stops the next step
        new SeekyAlarms().onReceive(app,new android.content.Intent(TransferWatch.CANCEL));
        try{w.at(1_500_000,2_000_000);fail();}catch(IOException e){assertTrue(e.getMessage().contains("Cancelado"));}
        w.end("foto.jpg",false);w.finish("0 ficheiros enviados.");
        assertEquals("Envio cancelado",nm.getNotification(TransferWatch.NOTE).extras.getCharSequence(Notification.EXTRA_TITLE).toString());
    }
}
