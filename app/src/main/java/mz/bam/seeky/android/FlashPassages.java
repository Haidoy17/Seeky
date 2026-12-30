package mz.bam.seeky.android;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * 5.60 · In the Flash: a phrase that is part of a verse ("da sua plenitude nos tem dado graça sobre graça") shows
 * the passage it comes from above the files; a touch opens it. "Perguntar à Seeky IA" finds it by meaning.
 */
final class FlashPassages {
    private FlashPassages() {}
    static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "seeky-flash-biblia"); t.setDaemon(true); return t; });
    static volatile int serial;
    static final Object QUIET = new Object();

    static void update(Context c, FlashPanelView panel, String query, Consumer<Intent> launch) { if (panel != null) update(c, panel.passages, panel.palette, query, launch); }
    /** 5.101: o que passa do Flash para o menu das passagens: uma referência ou qualquer trecho; nomes de ficheiros não. */
    static String typed(String query) { String q = query == null ? "" : query.trim(); return BibleReferences.lookup(q) != null || words(q) ? q : ""; }
    /** Um trecho, mesmo de uma só palavra, mas não um nome de ficheiro ("relatorio.pdf", "IMG_2024"). */
    static boolean words(String q) { return BibleFinder.looksLikeWords(q) || BibleFinder.searchable(q) && !q.matches("(?s).*[\\d_/\\\\@].*") && !q.matches("(?s).*\\.\\p{L}{2,5}\\s*") && BibleFinder.stems(q).size() > 0; }
    static void update(Context c, LinearLayout box, AppPalette palette, String query, Consumer<Intent> launch) {
        int id = ++serial;
        String q = query == null ? "" : query.trim();
        BibleReferences.Reference typed = q.isEmpty() ? null : BibleReferences.lookup(q);
        boolean phrase = BibleFinder.looksLikeWords(q);
        /* a escrever um trecho, os resultados anteriores ficam até chegarem os novos */
        if (!phrase || typed != null || box.getTag() == null) box.removeAllViews();
        box.setTag(phrase && typed == null ? "trecho" : null);
        if (typed == null && !words(q)) return;
        Context app = c.getApplicationContext(); boolean ready = BibleFinder.ready;
        if (phrase && !ready && box.getChildCount() == 0) box.addView(quiet(c, palette, "A procurar na Bíblia…"));
        WORK.execute(() -> {
            if (id != serial) return; // já se escreveu mais
            List<BibleFinder.Hit> hits = typed != null ? java.util.Collections.emptyList() : BibleFind.now(app, q, phrase ? 3 : 4); boolean ai = typed == null && phrase && BibleFind.aiReady(app), none = phrase && hits.isEmpty() && BibleFind.source(app) <= 0;
            box.post(() -> { if (id != serial || hits.isEmpty() && !none && phrase && !ready && !BibleFinder.ready) return; /* ainda a preparar: a mensagem fica */ show(c, box, palette, q, typed, phrase, hits, ai, none, launch); });
        });
        /* 5.104: com a Bíblia já preparada volta a procurar: apanha também erros de escrita e outras traduções */
        if (typed == null && !ready) BibleFind.warm(app, () -> { if (id != serial) return; if (BibleFinder.ready) update(c, box, palette, query, launch); else if (box.getChildCount() == 1 && box.getChildAt(0).getTag() == QUIET) box.removeAllViews(); });
    }
    private static void show(Context c, LinearLayout box, AppPalette palette, String q, BibleReferences.Reference typed, boolean phrase, List<BibleFinder.Hit> hits, boolean ai, boolean none, Consumer<Intent> launch) {
        box.removeAllViews();
        if (typed != null) { box.addView(row(c, palette, typed.title, AppLanguage.text(c, "Consultar a passagem (sem internet, guardar na nota…)"), () -> launch.accept(PassageActivity.lookup(c, typed.title)))); return; }
        if (!phrase) {
            /* uma ou duas palavras: os ficheiros continuam em primeiro, numa só linha ficam os versículos que as têm */
            if (hits.isEmpty()) return;
            StringBuilder where = new StringBuilder(); for (BibleFinder.Hit h : hits) { if (where.length() > 0) where.append(" · "); where.append(h.title()); }
            box.addView(row(c, palette, AppLanguage.text(c, "Versículos com estas palavras"), where, () -> launch.accept(PassageActivity.lookup(c, q)))); return;
        }
        if (none) { box.addView(row(c, palette, AppLanguage.text(c, "Encontrar passagem"), AppLanguage.text(c, "Descarregue uma Bíblia uma vez (Estudo bíblico → Descarregar uma Bíblia) para procurar versículos aqui, sem internet."), () -> launch.accept(PassageActivity.lookup(c, q)))); return; }
        boolean sure = BibleFinder.confident(hits);
        /* como no computador: até três passagens, a primeira com o texto e as outras numa linha */
        for (int i = 0; i < Math.min(3, hits.size()); i++) { BibleFinder.Hit h = hits.get(i);
            TextView v = row(c, palette, h.title() + (i == 0 && sure ? " · " + AppLanguage.text(c, "passagem encontrada") : ""), PassageLookup.marked(h.text, q, palette, i == 0 ? 130 : 70), () -> launch.accept(PassageActivity.intent(c, h.title(), null, false)));
            if (i > 0) { v.setMaxLines(2); v.setEllipsize(android.text.TextUtils.TruncateAt.END); v.setTextSize(13); v.setPadding(v.getPaddingLeft(), PlusUi.dp(c, 6), v.getPaddingRight(), PlusUi.dp(c, 6)); ((LinearLayout.LayoutParams) v.getLayoutParams()).bottomMargin = PlusUi.dp(c, 6); }
            box.addView(v); }
        if (hits.isEmpty() && !ai) return;
        LinearLayout more = new LinearLayout(c);
        if (!hits.isEmpty()) more.addView(link(c, palette, "search", "Passagens parecidas", () -> launch.accept(PassageActivity.lookup(c, q))));
        if (ai) more.addView(link(c, palette, "sparkle", hits.isEmpty() ? "Perguntar à Seeky IA que passagem é" : "Perguntar à IA", () -> launch.accept(PassageActivity.intent(c, null, q, true))));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = PlusUi.dp(c, 6); box.addView(more, lp);
    }
    private static TextView quiet(Context c, AppPalette p, String text) { TextView t = new TextView(c); t.setTag(QUIET); t.setText(AppLanguage.text(c, text)); t.setTextSize(13); t.setTextColor(p.muted); int pad = PlusUi.dp(c, 12); t.setPadding(pad, PlusUi.dp(c, 6), pad, PlusUi.dp(c, 10)); return t; }
    static LinearLayout link(Context c, AppPalette p, String symbol, String text, Runnable click) {
        LinearLayout b = new LinearLayout(c); b.setGravity(Gravity.CENTER_VERTICAL); b.setPadding(PlusUi.dp(c, 12), 0, PlusUi.dp(c, 12), 0); b.setMinimumHeight(PlusUi.dp(c, 40));
        b.addView(new Icons(c, symbol, p.accent), new LinearLayout.LayoutParams(PlusUi.dp(c, 16), PlusUi.dp(c, 16)));
        TextView t = new TextView(c); t.setText(AppLanguage.text(c, text)); t.setTextSize(13); t.setTextColor(p.accent); t.setTypeface(Typeface.create("sans-serif-medium", 0)); t.setSingleLine(true); t.setPadding(PlusUi.dp(c, 7), 0, 0, 0); b.addView(t);
        b.setContentDescription(AppLanguage.text(c, text)); b.setOnClickListener(v -> click.run()); Motion.touch(b); return b;
    }
    static TextView row(Context c, AppPalette p, String title, CharSequence sub, Runnable click) { TextView v = new TextView(c);
        SpannableStringBuilder s = new SpannableStringBuilder(title); s.setSpan(new StyleSpan(Typeface.BOLD), 0, s.length(), 0); s.setSpan(new ForegroundColorSpan(p.accent), 0, s.length(), 0);
        s.append('\n').append(sub); s.setSpan(new ForegroundColorSpan(p.muted), title.length() + 1, s.length(), 0);
        v.setText(s); v.setTextSize(14); v.setTextColor(p.ink); v.setMaxLines(4); v.setGravity(Gravity.CENTER_VERTICAL);
        int pad = PlusUi.dp(c, 12); v.setPadding(pad, PlusUi.dp(c, 9), pad, PlusUi.dp(c, 9));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(p.tint); bg.setCornerRadius(PlusUi.dp(c, 14)); v.setBackground(bg);
        v.setCompoundDrawablePadding(PlusUi.dp(c, 8)); v.setOnClickListener(x -> click.run()); v.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = PlusUi.dp(c, 8); v.setLayoutParams(lp);
        return v;
    }
}
