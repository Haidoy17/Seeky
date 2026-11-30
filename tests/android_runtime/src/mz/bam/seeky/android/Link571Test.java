package mz.bam.seeky.android;

import android.app.*;import java.io.*;import java.net.*;import java.nio.file.Files;import java.util.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** 5.71: the phone finds the computer without UDP, books being read travel both ways with where they stopped, and nothing a phone sends takes the computer down. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,application=Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class Link571Test {
    final Application app=RuntimeEnvironment.getApplication();
    /** The test computer of 5.49 with a shelf of books. */
    static final class ShelfPc implements SyncServer.Host {
        final Link549Test.FakePc pc;final File shelf;final List<String[]> got=new ArrayList<>();
        ShelfPc(File dir){pc=new Link549Test.FakePc(dir);shelf=new File(dir,"estante");shelf.mkdirs();}
        public String id(){return pc.id();}public String name(){return pc.name();}public String code(){return pc.code();}public void codeUsed(){pc.codeUsed();}public void codeFailed(){}
        public byte[] token(String d){return pc.token(d);}public void paired(String d,String n,byte[] t){pc.paired(d,n,t);}public java.security.KeyPair identity()throws Exception{return pc.identity();}
        public SyncState.Changes apply(String d,SyncState p){return pc.apply(d,p);}public SyncState state(String d,long s){return pc.state(d,s);}public void synced(String d,String n,SyncState.Changes c){}
        public List<String[]> outbox(){return pc.outbox();}public File outboxFile(String id){return pc.outboxFile(id);}public void taken(String id){pc.taken(id);}public File incoming(String n){return pc.incoming(n);}public void received(File f,String d){}
        public List<String[]> books(){List<String[]> out=new ArrayList<>();File[] all=shelf.listFiles();if(all!=null)for(File f:all)out.add(new String[]{SyncState.Progress.key(f.getName(),f.length()),f.getName(),""+f.length(),"pdf","7","120",""+System.currentTimeMillis()});return out;}
        public File bookFile(String key){for(File f:shelf.listFiles())if(SyncState.Progress.key(f.getName(),f.length()).equals(key))return f;return null;}
        public File bookTarget(String n){return SyncWire.unique(shelf,n);}
        public void receivedBook(File f,String kind,int pos,int total,long at,String d){got.add(new String[]{f.getName(),kind,""+pos,""+at});}
    }
    static final class Phone implements SyncClient.Books {
        final Map<String,byte[]> books=new LinkedHashMap<>();final Map<String,long[]> read=new HashMap<>();final Map<String,ByteArrayOutputStream> arrived=new LinkedHashMap<>();final List<String> positions=new ArrayList<>();
        public List<String[]> mine(){List<String[]> out=new ArrayList<>();for(Map.Entry<String,byte[]> b:books.entrySet()){long[] r=read.getOrDefault(b.getKey(),new long[]{0,0});out.add(new String[]{SyncState.Progress.key(b.getKey(),b.getValue().length),b.getKey(),""+b.getValue().length,"epub",""+r[0],"0",""+r[1]});}return out;}
        public InputStream open(String key){for(Map.Entry<String,byte[]> b:books.entrySet())if(SyncState.Progress.key(b.getKey(),b.getValue().length).equals(key))return new ByteArrayInputStream(b.getValue());return null;}
        public OutputStream create(String name,long size){ByteArrayOutputStream o=new ByteArrayOutputStream();arrived.put(name,o);return o;}
        public void received(String name,boolean ok,String kind,int pos,int total,long at){positions.add(name+"|"+ok+"|"+kind+"|"+pos);}
    }
    @Test public void booksBeingReadTravelBothWaysWithWhereTheyStopped()throws Exception{
        ShelfPc pc=new ShelfPc(new File(app.getCacheDir(),"pc571"));SyncServer server=new SyncServer(pc,0,0);server.start();
        try{
            SyncClient.Computer hello=SyncClient.hello("127.0.0.1",server.port(),1000);
            assertNotNull("o computador responde ao «estou aqui» por TCP",hello);assertEquals("pc-teste",hello.id);assertEquals("PC de teste",hello.name);
            SyncClient.Computer c=SyncClient.pair("127.0.0.1",server.port(),PhoneSync.device(app),"Telemóvel","123456");
            byte[] pcBook=new byte[700000];new Random(1).nextBytes(pcBook);Files.write(new File(pc.shelf,"Livro do PC.pdf").toPath(),pcBook);
            byte[] old=new byte[1000];Files.write(new File(pc.shelf,"Velho.pdf").toPath(),old);new File(pc.shelf,"Velho.pdf").setLastModified(1);
            Phone phone=new Phone();byte[] mine=new byte[400000];new Random(2).nextBytes(mine);phone.books.put("Livro do telemóvel.epub",mine);phone.read.put("Livro do telemóvel.epub",new long[]{12,System.currentTimeMillis()});
            phone.books.put("Nunca aberto.epub",new byte[500]);
            phone.books.put("Velho.pdf",old); // the same book on both: nothing goes across
            SyncClient.BookResult r=SyncClient.books(c,PhoneSync.device(app),"Telemóvel",phone);
            assertEquals("o livro que está a ler no telemóvel foi para o computador",1,r.sent);
            assertArrayEquals(mine,Files.readAllBytes(new File(pc.shelf,"Livro do telemóvel.epub").toPath()));
            assertEquals(Arrays.asList("Livro do telemóvel.epub","epub","12"),Arrays.asList(pc.got.get(0)).subList(0,3));
            assertEquals("o livro do computador chegou ao telemóvel",1,r.received);assertArrayEquals(pcBook,phone.arrived.get("Livro do PC.pdf").toByteArray());
            assertTrue("com a página onde ficou: "+phone.positions,phone.positions.contains("Livro do PC.pdf|true|pdf|7"));
            assertFalse("o livro nunca aberto não vai",new File(pc.shelf,"Nunca aberto.epub").exists());
            // a second time: everything is already on both sides
            SyncClient.BookResult again=SyncClient.books(c,PhoneSync.device(app),"Telemóvel",phone);
            assertEquals(0,again.sent);
        }finally{server.close();}
    }
    @Test public void garbageFromAPhoneDoesNotStopTheComputer()throws Exception{
        ShelfPc pc=new ShelfPc(new File(app.getCacheDir(),"pc571b"));SyncServer server=new SyncServer(pc,0,0);server.start();
        try{
            for(byte[] junk:new byte[][]{{0,0,0,5,'a','b'},{(byte)0x7f,(byte)0xff,(byte)0xff,(byte)0xff},"{\"op\":\"session2\",\"device\":\"x\"}".getBytes("UTF-8")}){
                try(Socket s=new Socket("127.0.0.1",server.port())){s.getOutputStream().write(junk);s.getOutputStream().flush();}
            }
            Thread.sleep(300);
            assertNotNull("o computador continua a responder",SyncClient.hello("127.0.0.1",server.port(),1000));
        }finally{server.close();}
    }
    @Test public void aBookFromTheComputerWaitsForTheShelfWithItsPage()throws Exception{
        PhoneSync.prefs(app).edit().remove("book_pending").commit();
        PhoneSync.Books b=new PhoneSync.Books(app);
        try(OutputStream o=b.create("Do PC.pdf",3)){o.write(new byte[]{1,2,3});}
        b.received("Do PC.pdf",true,"pdf",41,300,1234L);
        String pending=PhoneSync.prefs(app).getString("book_pending","");
        assertTrue(pending,pending.contains(SyncState.Progress.key("Do PC.pdf",3).replace("|","|"))&&pending.contains("\"position\":41"));
        assertTrue(new File(new File(PhoneSync.downloads(),"Livros"),"Do PC.pdf").isFile());
    }
}
