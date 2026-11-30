package mz.bam.seeky.android;

import java.io.StringReader;
import java.util.*;

/** 5.65 · Importar Bíblias: versículos juntos ("73-74") em USFM, como na Versão Fácil de Ler. */
public final class BibleImport565Test {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); System.out.println("PASS " + what); }
    public static void main(String[] args) throws Exception {
        List<String> got = new ArrayList<>(); BibleText.Sink sink = (b, c, v, t) -> got.add(b + " " + c + ":" + v + " " + t);
        String usfm = "\\id LUK\n\\c 1\n\\v 72 Ele mostrou misericórdia.\n\\v 73-74 Jurou a Abraão que nos libertaria.\n\\v 75 Para o servirmos.\n\\v 76a Tu, menino.";
        int n = BibleText.parse(new StringReader(usfm), sink, () -> false);
        check(n == 5, "73-74 dá os dois versículos: " + got);
        check(got.get(1).equals("Lucas 1:73 Jurou a Abraão que nos libertaria.") && got.get(2).equals("Lucas 1:74 Jurou a Abraão que nos libertaria."), "o texto junto fica em 73 e em 74");
        check(got.get(4).startsWith("Lucas 1:76 "), "76a lê-se como 76");
        check(Arrays.equals(BibleText.verses("12b-13"), new int[]{12, 13}) && Arrays.equals(BibleText.verses("5"), new int[]{5, 5}), "intervalos");
        // 5.67 · palavras de Jesus: USFM \wj … \wj* e USX <char style="wj">
        List<String> red = new ArrayList<>(); got.clear();
        BibleText.RED.set((b, c, v, r) -> red.add(b + " " + c + ":" + v + " " + r));
        try {
            BibleText.parse(new StringReader("\\id JHN\n\\c 14\n\\v 6 Respondeu-lhe Jesus: \\wj Eu sou o caminho, e a verdade, e a vida.\\wj*\n\\v 7 Sem cor."), sink, () -> false);
            check(got.get(0).equals("João 14:6 Respondeu-lhe Jesus: Eu sou o caminho, e a verdade, e a vida.") && !got.get(0).contains("\u0001"), "USFM: texto limpo, sem marcas: " + got);
            String t = got.get(0).substring("João 14:6 ".length()); String[] ab = red.get(0).split(" ")[2].split("-");
            check(red.size() == 1 && t.substring(Integer.parseInt(ab[0]), Integer.parseInt(ab[1])).equals("Eu sou o caminho, e a verdade, e a vida."), "USFM: as palavras de Jesus ficam marcadas: " + red);
            got.clear(); red.clear();
            String usx = "<?xml version=\"1.0\" encoding=\"utf-8\"?><usx version=\"3.0\"><book code=\"JHN\" style=\"id\"/><chapter number=\"11\" style=\"c\"/><para style=\"p\"><verse number=\"35\" style=\"v\"/>Jesus chorou. <verse number=\"43\" style=\"v\"/>E clamou: <char style=\"wj\">Lázaro, sai para fora.</char></para></usx>";
            BibleUsx.read(new java.io.ByteArrayInputStream(usx.getBytes("UTF-8")), sink, () -> false, () -> {});
            check(got.size() == 2 && got.get(1).equals("João 11:43 E clamou: Lázaro, sai para fora."), "USX: texto limpo: " + got);
            t = got.get(1).substring("João 11:43 ".length()); ab = red.get(0).split(" ")[2].split("-");
            check(red.size() == 1 && red.get(0).startsWith("João 11:43 ") && t.substring(Integer.parseInt(ab[0]), Integer.parseInt(ab[1])).equals("Lázaro, sai para fora."), "USX: palavras de Jesus marcadas: " + red);
            // 5.68 · a fala de Jesus logo no início do versículo (o caso mais comum) também fica marcada
            got.clear(); red.clear();
            BibleText.parse(new StringReader("\\id JHN\n\\c 14\n\\v 1 \\wj Não se turbe o vosso coração.\\wj*\n"), sink, () -> false);
            check(got.get(0).equals("João 14:1 Não se turbe o vosso coração.") && red.equals(Collections.singletonList("João 14:1 0-" + "Não se turbe o vosso coração.".length())), "USFM: Jesus no início do versículo: " + red);
            got.clear(); red.clear();
            BibleUsx.read(new java.io.ByteArrayInputStream("<usx version=\"3.0\"><book code=\"JHN\"/><chapter number=\"14\"/><para style=\"p\"><verse number=\"1\"/><char style=\"wj\">Não se turbe o vosso coração.</char> <verse number=\"2\"/><char style=\"wj\">Na casa de meu Pai</char> há moradas.</para></usx>".getBytes("UTF-8")), sink, () -> false, () -> {});
            check(red.equals(Arrays.asList("João 14:1 0-" + "Não se turbe o vosso coração.".length(), "João 14:2 0-" + "Na casa de meu Pai".length())), "USX: Jesus no início do versículo: " + red + " " + got);
            // 5.68 · títulos de secção em USFM (\\s1) e USX (para s1)
            List<String> heads = new ArrayList<>(); BibleText.TITLE.set((b, c, v, o, h) -> heads.add(b + " " + c + ":" + v + " #" + o + " " + h)); got.clear();
            BibleText.parse(new StringReader("\\id JHN\n\\c 3\n\\s1 Jesus e Nicodemos\n\\v 1 Havia um homem.\n\\v 2 Este foi ter.\n\\s1 O amor de Deus\n\\v 16 Porque Deus amou o mundo."), sink, () -> false);
            check(heads.equals(Arrays.asList("João 3:1 #0 Jesus e Nicodemos", "João 3:16 #0 O amor de Deus")) && got.size() == 3 && !got.toString().contains("Nicodemos"), "USFM: títulos antes do versículo certo e fora do texto: " + heads);
            heads.clear(); got.clear();
            String usx2 = "<?xml version=\"1.0\" encoding=\"utf-8\"?><usx version=\"3.0\"><book code=\"GEN\" style=\"id\"/><chapter number=\"1\" style=\"c\"/><para style=\"s1\">A criação</para><para style=\"p\"><verse number=\"1\" style=\"v\"/>No princípio. <verse number=\"2\" style=\"v\"/>A terra.</para><para style=\"s1\">O sétimo dia<note style=\"f\">nota</note></para><para style=\"p\"><verse number=\"3\" style=\"v\"/>Deus disse.</para></usx>";
            BibleUsx.read(new java.io.ByteArrayInputStream(usx2.getBytes("UTF-8")), sink, () -> false, () -> {});
            check(heads.equals(Arrays.asList("Génesis 1:1 #0 A criação", "Génesis 1:3 #0 O sétimo dia")) && got.size() == 3 && got.get(1).equals("Génesis 1:2 A terra."), "USX: títulos guardados, sem notas e fora do texto: " + heads + " " + got);
        } finally { BibleText.RED.remove(); BibleText.TITLE.remove(); }
        check(BibleText.tidy("Respondeu-lhe Jesus : Eu sou o caminho , e a vida ; ( mim ) .").equals("Respondeu-lhe Jesus: Eu sou o caminho, e a vida; (mim)."), "5.70: sem espaços antes da pontuação (ARA interlinear)");
        boolean bad = false; try { BibleText.verses("x"); } catch (java.io.IOException e) { bad = true; } check(bad, "número inválido recusado com mensagem clara");
    }
}
