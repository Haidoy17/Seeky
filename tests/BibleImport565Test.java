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
        boolean bad = false; try { BibleText.verses("x"); } catch (java.io.IOException e) { bad = true; } check(bad, "número inválido recusado com mensagem clara");
    }
}
