package mz.bam.seeky.android;
import java.util.*;

public class BibleTopics580Test {
 static int passed=0;
 static void check(boolean b,String name){if(!b)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
 public static void main(String[]args){
  List<BibleTopics.Topic> all=BibleTopics.all();
  check(all.size()>=80,"pelo menos 80 temas ("+all.size()+")");
  Set<String> names=new HashSet<>();for(BibleTopics.Topic t:all)names.add(BibleTopics.fold(t.name));check(names.size()==all.size(),"sem temas repetidos");
  List<String> bad=new ArrayList<>();int refs=0;
  for(BibleTopics.Topic t:all){
   if(t.refs.size()<7)bad.add(t.name+": só "+t.refs.size());
   Set<String> seen=new HashSet<>();
   for(String r:t.refs){refs++;BibleReferences.Reference ref=BibleReferences.lookup(r);
    if(ref==null||!ref.explicit||ref.verse<=0){bad.add(t.name+": "+r);continue;}
    if(ref.chapter>BibleReferences.chapters(ref.book))bad.add(t.name+": capítulo fora do livro "+r);
    if(!seen.add(ref.title))bad.add(t.name+": repetida "+r);}
   if(BibleTopics.passages(t,false).size()!=t.refs.size())bad.add(t.name+": passagens perdidas");
  }
  check(bad.isEmpty(),"todas as "+refs+" referências se lêem como passagens "+bad);
  check(BibleTopics.search("agrad").get(0).name.equals("Agradecimento")&&BibleTopics.search("agradecimento").size()==1,"procura pelo nome do tema");
  check(BibleTopics.search("perdao").get(0).name.equals("Perdão")&&!BibleTopics.search("forgiveness").isEmpty(),"procura sem acentos e em inglês");
  check(BibleTopics.search("").size()==all.size()&&BibleTopics.search("xyzw").isEmpty(),"procura vazia mostra todos; sem resultados fica vazia");
  check(BibleTopics.named("Agradecimento").initials().equals("Ag")&&BibleTopics.named("Ajuda").initials().equals("Aj"),"iniciais do círculo");
  List<BibleReferences.Reference> rel=BibleTopics.passages(BibleTopics.named("Agradecimento"),false),ord=BibleTopics.passages(BibleTopics.named("Agradecimento"),true);
  check(rel.get(0).title.startsWith("Salmos 92")&&rel.get(1).book.equals("Colossenses"),"ordem do tema: a mais directa primeiro");
  List<String> books=BibleReferences.books(true);boolean sorted=true;for(int i=1;i<ord.size();i++)if(books.indexOf(ord.get(i).book)<books.indexOf(ord.get(i-1).book))sorted=false;
  check(sorted&&ord.get(0).book.equals("Primeiro Crónicas")||sorted&&books.indexOf(ord.get(0).book)<books.indexOf("Salmos"),"ordem bíblica: dos primeiros livros aos últimos");
  check(BibleTopics.popular().size()==BibleTopics.POPULAR.length,"temas mais procurados existem");
  check(BibleTopics.shareText(BibleTopics.named("Paz"),Collections.singletonList(new String[]{"João 14:27","Deixo-vos a paz"})).startsWith("Paz\n\nJoão 14:27\nDeixo-vos a paz"),"partilhar um tema inteiro");
  System.out.println(passed+" verificações dos temas bíblicos");
 }
}
