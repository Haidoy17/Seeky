package mz.bam.seeky.android;

import java.text.Normalizer;
import java.util.*;

/**
 * Comentários e dicionários MyBible: o que é igual no telemóvel e no computador (reconhecer o ficheiro,
 * procurar uma palavra sem ligar a acentos nem ao plural, partir a definição em parágrafos).
 */
final class BibleWords {
    static final String COMMENTS = "commentaries", DICTIONARY = "dictionary";
    /** Uma definição maior do que isto é cortada, para caber na memória de um telemóvel modesto. */
    static final int MAX_DEFINITION = 400000, MAX_ENTRIES = 400000;
    private BibleWords() {}

    static String name(String file) { return file == null ? "" : file.substring(Math.max(file.lastIndexOf('/'), file.lastIndexOf('\\')) + 1).trim(); }
    /** O tipo pelo nome do ficheiro («X.dictionary.SQLite3»), ou vazio. */
    static String kind(String file) {
        String n = name(file).toLowerCase(Locale.ROOT);
        return n.matches(".*\\.commentaries\\.sqlite3?") ? COMMENTS : n.matches(".*\\.dictionary\\.sqlite3?") ? DICTIONARY : "";
    }
    /** Nome a mostrar quando o módulo não traz descrição. */
    static String title(String file) {
        String t = name(file).replaceFirst("(?i)(\\.(commentaries|dictionary))?\\.[a-z0-9]{1,8}$", "").replace('_', ' ').replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? "MyBible" : t.length() > 120 ? t.substring(0, 120) : t;
    }

    /** A palavra sem maiúsculas, acentos nem pontuação; os números de Strong sem zeros à esquerda (G0026 = g26). */
    static String key(String word) {
        String k = Normalizer.normalize(word == null ? "" : word, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        if (k.matches("[gh] ?0*[0-9]{1,5}")) k = k.replaceFirst("^([gh]) ?0*(?=[0-9])", "$1");
        return k.length() > 120 ? k.substring(0, 120).trim() : k;
    }
    /** A palavra e, a seguir, o singular provável: «corações» também encontra «coração». */
    static List<String> forms(String word) {
        String k = key(word); Set<String> out = new LinkedHashSet<>(); if (k.isEmpty()) return new ArrayList<>(); out.add(k);
        if (k.length() > 3 && k.endsWith("s") && k.indexOf(' ') < 0) {
            if (k.endsWith("oes") || k.endsWith("aes")) out.add(k.substring(0, k.length() - 3) + "ao");
            if (k.endsWith("ns")) out.add(k.substring(0, k.length() - 2) + "m");
            if (k.endsWith("ais") || k.endsWith("eis") || k.endsWith("ois")) out.add(k.substring(0, k.length() - 2) + "l");
            if (k.endsWith("res") || k.endsWith("zes") || k.endsWith("ses")) out.add(k.substring(0, k.length() - 2));
            out.add(k.substring(0, k.length() - 1));
        }
        return new ArrayList<>(out);
    }
    static final Set<String> COMMON = new HashSet<>(Arrays.asList(("para pelo pela pelos pelas como mais isso isto esse essa este esta esses essas estes estas aquele aquela aqueles aquelas "
        + "quando porque pois tambem entao assim onde qual quais quem todo toda todos todas cada sobre entre ainda nao sim seu sua seus suas dele dela deles delas nosso nossa vosso vossa "
        + "foram eram tinha tinham sera serao seja sejam esta estao estava estavam havia houve disse dizer dizia fazer fez feito tendo sido sendo voce voces eles elas lhes comigo contigo muito muita muitos muitas "
        + "that this with from they them their there have were will shall unto your which when what then than").split(" ")));
    /** As palavras de um versículo que vale a pena procurar, pela ordem em que aparecem e sem repetir. */
    static List<String> words(String verse) {
        List<String> out = new ArrayList<>(); Set<String> seen = new HashSet<>();
        for (String w : (verse == null ? "" : verse.replaceAll("<[^>]*>", " ")).split("[^\\p{L}\\p{M}\\p{N}]+")) {
            String k = key(w); if (k.length() < 3 || COMMON.contains(k) || k.matches("[0-9]+") || !seen.add(k)) continue;
            out.add(w); if (out.size() >= 60) break;
        }
        return out;
    }
    /** O HTML de uma definição em parágrafos ainda por limpar, nenhum longo de mais para a limpeza. */
    static List<String> blocks(String html) {
        String h = html == null ? "" : html.length() > MAX_DEFINITION ? html.substring(0, MAX_DEFINITION) : html;
        h = h.replaceAll("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>", "").replaceAll("(?i)<li\\b[^>]*>", "\n• ").replaceAll("(?i)<(br|hr|/?p|/?div|/?h[1-6]|/?ul|/?ol|/li|/?tr|/?table|/?blockquote)\\b[^>]*>", "\n").replaceAll("(?i)</t[dh]\\s*>", " · ");
        List<String> out = new ArrayList<>();
        for (String line : h.split("[\r\n]+")) {
            for (int at = 0; at < line.length(); ) {
                int end = Math.min(line.length(), at + 60000);
                if (end < line.length()) { int space = line.lastIndexOf(' ', end); if (space > at) end = space; }
                String part = line.substring(at, end); if (!part.trim().isEmpty()) out.add(part); at = end;
            }
        }
        return out;
    }
    /** Uma linha para as listas de resultados. */
    static String brief(String definition) { String b = definition.replaceAll("\\s+", " ").trim(); return b.length() > 110 ? b.substring(0, 109).trim() + "…" : b; }

    /** Uma entrada de dicionário encontrada. */
    static final class Entry {
        final String topic, text, dictionary;
        Entry(String topic, String text, String dictionary) { this.topic = topic; this.text = text; this.dictionary = dictionary; }
    }
}
