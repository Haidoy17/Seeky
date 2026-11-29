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
        } finally { BibleText.RED.remove(); }
        boolean bad = false; try { BibleText.verses("x"); } catch (java.io.IOException e) { bad = true; } check(bad, "número inválido recusado com mensagem clara");
    }
}
