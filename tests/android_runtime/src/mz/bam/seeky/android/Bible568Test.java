package mz.bam.seeky.android;

import android.app.*;import android.database.*;
import java.io.*;import java.util.*;import java.util.zip.*;import org.json.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** 5.68: a real import (the job the phone runs) keeps the section titles and the words of Jesus of USX and USFM Bibles. */
@RunWith(RobolectricTestRunner.class) @Config(manifest=Config.NONE,sdk=33,application=Application.class) @LooperMode(LooperMode.Mode.PAUSED)
public class Bible568Test {
 WorkTestSupport w;@Before public void before()throws Exception{w=new WorkTestSupport();try(PlusStore db=new PlusStore(w.app)){db.getWritableDatabase().delete("bible_verses",null,null);db.getWritableDatabase().delete("bible_sources",null,null);}try(BibleTitles t=new BibleTitles(w.app)){t.getWritableDatabase().delete("titles",null,null);}}
 @After public void close(){w.close();}
 long imported(String id)throws Exception{w.run(id);try(PlusStore db=new PlusStore(w.app)){return DatabaseUtils.longForQuery(db.getReadableDatabase(),"SELECT MAX(id) FROM bible_sources",null);}}
 String message(String id)throws Exception{try(TaskStore t=new TaskStore(w.app)){return t.job(id).s("message");}}
 @Test public void usxZipKeepsTitlesAndWordsOfJesus()throws Exception{
  File zip=new File(w.app.getCacheDir(),"ARA_usx.zip");
  try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(zip))){
   z.putNextEntry(new ZipEntry("USX_1/JHN.usx"));z.write(("<?xml version=\"1.0\" encoding=\"utf-8\"?><usx version=\"3.0\"><book code=\"JHN\" style=\"id\"/><chapter number=\"14\" style=\"c\"/><para style=\"s1\">Jesus, o caminho para o Pai</para><para style=\"p\"><verse number=\"5\" style=\"v\"/>Disse-lhe Tomé: Senhor, não sabemos. <verse number=\"6\" style=\"v\"/>Respondeu-lhe Jesus: <char style=\"wj\">Eu sou o caminho, e a verdade, e a vida.</char> <verse number=\"7\" style=\"v\"/><char style=\"wj\">Se vós me conhecêsseis.</char></para></usx>").getBytes("UTF-8"));z.closeEntry();
   z.putNextEntry(new ZipEntry("USX_1/._JHN.usx"));z.write(new byte[]{0,5,22,7,0,2,0,0});z.closeEntry();
  }
  String id=w.job("bible",new JSONObject().put("uri",w.source("zip","ARA_usx.zip",zip).toString()).put("title","ARA").put("name","ARA_usx.zip").put("mime","application/zip"));
  long s=imported(id);
  Map<String,List<String>> heads=BibleTitles.chapters(w.app,s,"João",14,14);
  assertEquals(Collections.singletonList("Jesus, o caminho para o Pai"),heads.get("14:5"));
  Map<Integer,int[]> red=BibleTitles.red(w.app,s,"João",14);assertTrue("palavras de Jesus guardadas: "+red.keySet(),red.containsKey(6));
  String v;try(PlusStore db=new PlusStore(w.app)){v=db.rows("bible_verses","source=? AND verse=6",new String[]{""+s},null,1).get(0).s("value");}
  assertEquals("Eu sou o caminho, e a verdade, e a vida.",v.substring(red.get(6)[0],red.get(6)[1]));
  assertTrue("Jesus no início do versículo 7",red.containsKey(7)&&red.get(7)[0]==0);
  String m=message(id);assertTrue(m,m.contains("1 títulos")&&m.contains("2 versículos com palavras de Jesus"));
 }
 @Test public void usfmKeepsTitlesAndWordsOfJesusAndSaysWhenThereAreNone()throws Exception{
  File f=new File(w.app.getCacheDir(),"luk.usfm");
  try(Writer out=new OutputStreamWriter(new FileOutputStream(f),"UTF-8")){out.write("\\id LUK\n\\c 1\n\\s1 O anúncio\n\\v 1 Houve um sacerdote.\n\\v 2 \\wj Não temas.\\wj*\n");}
  String id=w.job("bible",new JSONObject().put("uri",w.source("text","luk.usfm",f).toString()).put("title","VFL").put("name","luk.usfm").put("mime","text/plain"));
  long s=imported(id);
  String dbg;try(BibleTitles t=new BibleTitles(w.app);android.database.Cursor q=t.getReadableDatabase().rawQuery("SELECT source,book,chapter,verse,ord,value FROM titles",null)){StringBuilder b=new StringBuilder();while(q.moveToNext())b.append(q.getLong(0)+"|"+q.getString(1)+"|"+q.getInt(2)+":"+q.getInt(3)+"#"+q.getInt(4)+" "+q.getString(5)+"; ");dbg=b+" source="+s+" msg="+message(id);}
  assertEquals(dbg,Collections.singletonList("O anúncio"),BibleTitles.chapters(w.app,s,"Lucas",1,1).get("1:1"));
  assertTrue(dbg,BibleTitles.red(w.app,s,"Lucas",1).containsKey(2));
  File g=new File(w.app.getCacheDir(),"gen.usfm");
  try(Writer out=new OutputStreamWriter(new FileOutputStream(g),"UTF-8")){out.write("\\id GEN\n\\c 1\n\\v 1 No princípio.\n");}
  String id2=w.job("bible",new JSONObject().put("uri",w.source("text","gen.usfm",g).toString()).put("title","Sem").put("name","gen.usfm").put("mime","text/plain"));
  imported(id2);assertTrue(message(id2),message(id2).contains("esta tradução não marca as palavras de Jesus"));
 }
}
