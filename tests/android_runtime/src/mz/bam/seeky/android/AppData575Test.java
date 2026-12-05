package mz.bam.seeky.android;

import android.app.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.Files;import java.util.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.*;import static org.junit.Assert.*;

/** 5.75: copying an app's folder out goes on past the files Android will not open, and says which and why. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,application=Application.class)
public class AppData575Test {
    final Application app=RuntimeEnvironment.getApplication();
    @Test public void unreadableFilesAreListedAndTheRestIsCopied()throws Exception{
        File root=Files.createTempDirectory("seeky-575").toFile();
        File mb=new File(root,"Android/data/ua.mybible/files/MyBible");new File(mb,"modules").mkdirs();
        Files.write(new File(mb,"modules/ARA.SQLite3").toPath(),"biblia".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(mb,"settings.xml").toPath(),"<x/>".getBytes(StandardCharsets.UTF_8));
        // A file the service cannot open (here: a link to nothing; on the phone: a file private to MyBible).
        Files.createSymbolicLink(new File(mb,"modules/privado.SQLite3").toPath(),new File(root,"nao-existe").toPath());
        SeekyShellService service=new SeekyShellService(new String[]{root.getPath()});
        File out=new File(app.getCacheDir(),"MyBible-copia");List<String> failed=new ArrayList<>();
        int copied=ShizukuFiles.copyFolderOut(service,root.getPath()+"/Android/data/ua.mybible/files/MyBible",out,new int[]{100},failed,"");
        assertEquals("os outros dois ficheiros foram copiados",2,copied);
        assertEquals("biblia",new String(Files.readAllBytes(new File(out,"modules/ARA.SQLite3").toPath()),StandardCharsets.UTF_8));
        assertEquals(1,failed.size());assertTrue(failed.get(0),failed.get(0).startsWith("modules/privado.SQLite3: "));
        assertFalse("não fica meio ficheiro",new File(out,"modules/privado.SQLite3").exists());
        assertTrue(ShizukuFiles.why(new IOException("open failed: EACCES (Permission denied)")).startsWith("o Android não deixa ler"));
        try{ShizukuFiles.copyFolderOut(service,root.getPath()+"/Android/data/ua.mybible/files/MyBible",new File(app.getCacheDir(),"c2"),new int[]{100});fail("a forma antiga ainda avisa");}catch(IOException expected){}
        AppData544Test.release(service);
    }
}
