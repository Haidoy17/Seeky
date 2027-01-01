package mz.bam.seeky.android;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Bíblias em português que o Seeky pode oferecer para descarregar (Android e Windows): as de licença
 * livre do eBible.org e as que uma editora autorizou por escrito, publicadas em entrega/biblias.json.
 * Uma tradução com direitos reservados só entra nessa lista com a autorização guardada.
 */
final class BibleFree {
    static final String EBIBLE = "https://ebible.org/Scriptures/";
    static final String AUTHORIZED = "https://raw.githubusercontent.com/Haidoy17/Seeky/main/entrega/biblias.json";
    /** Os ficheiros autorizados só podem vir desta pasta do Seeky. */
    static final String FILES = "https://raw.githubusercontent.com/Haidoy17/Seeky/main/entrega/biblias/";
    static final long MAX_ZIP = 80L * 1024 * 1024, MAX_BOOK = 16L * 1024 * 1024;

    private BibleFree() {}

    static final class Item {
        final String id, title, detail, license, url, sha256;
        Item(String id, String title, String detail, String license, String url, String sha256) {
            this.id = id; this.title = title; this.detail = detail; this.license = license; this.url = url; this.sha256 = sha256;
        }
        /** Módulo MyBible (autorizado) em vez do ZIP USFM do eBible.org. */
        boolean module() { return url.endsWith(".SQLite3"); }
        String file() { return id + (module() ? ".SQLite3" : ".usfm"); }
    }

    /** Em destaque, sem precisar do catálogo. Títulos e licenças conferidos no eBible.org (2026-12-29). */
    static List<Item> featured() {
        List<Item> out = new ArrayList<>();
        out.add(ebible("porbr2018", "Bíblia Livre", "Baseada na Almeida · Bíblia completa", "CC BY 3.0 BR · © 2018 Diego Santos, Mario Sérgio e Marco Teles"));
        out.add(ebible("poronbv", "Biblica® Open Nova Bíblia Viva 2007", "Linguagem actual · Bíblia completa", "CC BY-SA 4.0 · © 2007, 2010 Biblica, Inc."));
        out.add(ebible("porbrbsl", "Bíblia Portuguesa Mundial", "Bíblia completa com deuterocanónicos", "Domínio público"));
        out.add(ebible("porblt", "Bíblia Livre Para Todos", "Linguagem simples · Novo Testamento", "CC BY-SA 4.0 · © 2022 Free Bible Ministry, Inc."));
        return out;
    }

    private static Item ebible(String id, String title, String detail, String license) { return new Item(id, title, detail, license, EBIBLE + id + "_usfm.zip", ""); }

    /** Lista autorizada; uma entrada sem autorização, sem SHA-256 ou de outro endereço é ignorada. */
    static List<Item> authorized(String json) throws org.json.JSONException {
        List<Item> out = new ArrayList<>();
        JSONArray list = new JSONObject(json).optJSONArray("versions");
        for (int i = 0; list != null && i < Math.min(200, list.length()); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id"), title = o.optString("title").trim(), license = o.optString("license").trim(), url = o.optString("url"), sha = o.optString("sha256").toLowerCase(Locale.ROOT);
            if (!id.matches("[A-Za-z0-9_-]{2,40}") || title.isEmpty() || license.isEmpty() || !sha.matches("[0-9a-f]{64}")) continue;
            if (!url.startsWith(FILES) || !url.substring(FILES.length()).matches("[A-Za-z0-9_-]+(\\.SQLite3|_usfm\\.zip)")) continue;
            out.add(new Item(id, title, o.optString("detail"), license, url, sha));
        }
        return out;
    }

    /**
     * Nome da tradução a partir do ficheiro («A21.SQLite3» → «A21»), ou vazio quando o ficheiro não é
     * texto bíblico (comentários, dicionários, títulos, planos e índices do MyBible).
     */
    static String title(String file) {
        String name = file == null ? "" : file.substring(Math.max(file.lastIndexOf('/'), file.lastIndexOf('\\')) + 1).trim();
        if (name.matches("(?i).*\\.(commentaries|dictionary|subheadings|crossreferences|cross_references|plan|devotions|search|ref|words)\\.sqlite3?")) return "";
        name = name.replaceFirst("\\.[^.]{1,8}$", "").replace('_', ' ').replaceAll("\\s+", " ").trim();
        return name.length() > 120 ? name.substring(0, 120) : name;
    }

    /**
     * Acrescentos da Septuaginta que o MyBible numera à parte e o Seeky não tem como livro (Canção dos Três
     * Jovens, Suzana, Bel e o Dragão, Oração de Manassés): ficam de fora sem impedir o resto da Bíblia.
     */
    static boolean addition(int number) { return number == 323 || number == 325 || number == 345 || number == 790; }

    /** Limpa uma linha USFM para a importação: tira notas, referências cruzadas e atributos de palavras. */
    static String clean(String usfm) {
        String t = usfm.replaceAll("(?s)\\\\f[e]? .*?\\\\f[e]?\\*", "")
                .replaceAll("(?s)\\\\x .*?\\\\x\\*", "")
                .replaceAll("(?s)\\\\rq .*?\\\\rq\\*", "")
                .replaceAll("\\|[^\\\\|]*?(\\\\\\+?w\\*)", "$1");
        return t.replaceAll("(?m)(?<!^)[ \\t]*(\\\\[cv] [0-9])", "\n$1");
    }

    /** Junta os livros USFM do ZIP (ordem do ficheiro, só livros reconhecidos); devolve o número de livros. */
    static int combine(InputStream zip, Writer out) throws IOException {
        TreeMap<String, String> books = new TreeMap<>();
        long total = 0;
        try (ZipInputStream z = new ZipInputStream(zip)) {
            ZipEntry e;
            int entries = 0;
            while ((e = z.getNextEntry()) != null) {
                if (++entries > 5000) throw new IOException("ZIP com demasiadas entradas.");
                String name = e.getName();
                if (e.isDirectory() || !name.toLowerCase(Locale.ROOT).endsWith(".usfm") || name.contains("..")) continue;
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buffer = new byte[65536];
                for (int n; (n = z.read(buffer)) != -1; ) {
                    b.write(buffer, 0, n);
                    if (b.size() > MAX_BOOK) throw new IOException("Livro acima de 16 MB.");
                }
                total += b.size();
                if (total > 4 * MAX_ZIP) throw new IOException("Bíblia demasiado grande.");
                String text = b.toString("UTF-8");
                if (text.startsWith("\ufeff")) text = text.substring(1);
                String id = "";
                for (String line : text.split("\n", 30)) if (line.startsWith("\\id ")) { id = line.substring(4).trim().split("\\s+")[0]; break; }
                if (id.isEmpty() || BibleText.code(id).isEmpty()) continue;
                books.put(name.substring(name.lastIndexOf('/') + 1), clean(text));
            }
        }
        for (String text : books.values()) { out.write(text); if (!text.endsWith("\n")) out.write('\n'); }
        return books.size();
    }

    static String sha256(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            java.security.MessageDigest d = java.security.MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) != -1; ) d.update(b, 0, n);
            StringBuilder out = new StringBuilder();
            for (byte x : d.digest()) out.append(String.format(Locale.ROOT, "%02x", x & 255));
            return out.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }
}
