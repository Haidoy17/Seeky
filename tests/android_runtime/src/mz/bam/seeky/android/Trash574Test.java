package mz.bam.seeky.android;

import android.app.*;import android.database.Cursor;import java.io.*;import java.util.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** 5.74: sending to the trash no longer scans the whole catalogue per file; the right rows leave, by the index. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=33,application=Application.class)
public class Trash574Test {
    final Application app=RuntimeEnvironment.getApplication();
    Catalog.Entry entry(File root,String path)throws IOException{File f=new File(root,path);f.getParentFile().mkdirs();try(FileOutputStream o=new FileOutputStream(f)){o.write(1);}return StorageAccess.entry(f,root);}
    int count(Catalog db,String where){try(Cursor c=db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM files WHERE "+where,null)){c.moveToFirst();return c.getInt(0);}}
    @Test public void folderAndFilesLeaveByTheIndexAndSiblingsStay()throws Exception{
        File root=new File(app.getCacheDir(),"vol574");root.mkdirs();
        try(Catalog db=new Catalog(app)){
            List<Catalog.Entry> es=new ArrayList<>();
            for(int i=0;i<40;i++)es.add(entry(root,"Docs/a"+i+".pdf"));
            es.add(entry(root,"Docs/Sub/fundo.pdf"));es.add(entry(root,"Docs2/outro.pdf"));es.add(entry(root,"Docs-old/velho.pdf"));es.add(entry(root,"Fotos/f.jpg"));
            db.metadata(es);
            String docs=new File(root,"Docs").getAbsolutePath();
            assertEquals(41,count(db,"path LIKE '"+docs+"/%'"));
            db.removeFiles(Arrays.asList(new File(root,"Docs/a0.pdf"),new File(root,"Docs/a1.pdf")));
            assertEquals(39,count(db,"path LIKE '"+docs+"/%'"));
            db.removePath(new File(root,"Docs"));
            assertEquals("a pasta e a subpasta saem",0,count(db,"path LIKE '"+docs+"/%'"));
            assertEquals("Docs2, Docs-old e Fotos ficam",3,count(db,"1=1"));
            StringBuilder plan=new StringBuilder();
            try(Cursor c=db.getReadableDatabase().rawQuery("EXPLAIN QUERY PLAN SELECT 1 FROM files WHERE parent=? OR (parent>=? AND parent<?)",new String[]{docs,docs+"/",docs+"0"})){while(c.moveToNext())plan.append(c.getString(c.getColumnCount()-1)).append('\n');}
            assertTrue("usa o índice, não percorre tudo: "+plan,plan.toString().contains("files_parent")&&!plan.toString().contains("SCAN files"));
        }
    }
}
