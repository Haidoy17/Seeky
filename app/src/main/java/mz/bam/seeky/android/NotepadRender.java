package mz.bam.seeky.android;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.pdf.PdfDocument;
import android.text.*;
import android.text.style.*;
import android.util.LruCache;
import android.view.View;
import java.io.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How notes look: live styling of the marks while typing (the marks fade, the text takes the style),
 * the clean reading view (tasks to tick, voice recordings to play, pictures, tables) and the PDF.
 */
final class NotepadRender {
    interface Actions { void toggle(int line); void play(String ref); }
    static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(24 * 1024 * 1024) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); } };
    static Bitmap bitmap(Context c, String ref, int maxWidth) {
        if (ref == null || maxWidth <= 0) return null;
        String key = ref + "@" + maxWidth;
        Bitmap hit = CACHE.get(key);
        if (hit != null) return hit;
        File f = NotepadStore.media(c, ref);
        if (f == null || !f.isFile()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0) return null;
        int sample = 1; while (o.outWidth / (sample * 2) >= maxWidth) sample *= 2;
        BitmapFactory.Options d = new BitmapFactory.Options(); d.inSampleSize = sample;
        Bitmap b = BitmapFactory.decodeFile(f.getPath(), d);
        if (b == null) return null;
        if (b.getWidth() > maxWidth) b = Bitmap.createScaledBitmap(b, maxWidth, Math.max(1, b.getHeight() * maxWidth / b.getWidth()), true);
        CACHE.put(key, b);
        return b;
    }

    // ---------------------------------------------------------------- live styling
    interface Mine {}
    static final class Bold extends StyleSpan implements Mine { Bold() { super(Typeface.BOLD); } }
    static final class Italic extends StyleSpan implements Mine { Italic() { super(Typeface.ITALIC); } }
    static final class Under extends UnderlineSpan implements Mine {}
    static final class Strike extends StrikethroughSpan implements Mine {}
    static final class Mark extends BackgroundColorSpan implements Mine { Mark(int c) { super(c); } }
    static final class Ink extends ForegroundColorSpan implements Mine { Ink(int c) { super(c); } }
    static final class Size extends RelativeSizeSpan implements Mine { Size(float s) { super(s); } }
    /** The stripe beside a quote; 5.63: it covers only the text, not the room left under the block. */
    static final class Quote implements LeadingMarginSpan, LineBackgroundSpan, Mine {
        /** 5.82: a soft tint behind the quoted passage, so a verse in a note reads as one block. */
        @Override public void drawBackground(Canvas c, Paint p, int left, int right, int top, int baseline, int bottom, CharSequence text, int start, int end, int line) {
            int from = top, to = bottom;
            if (text instanceof Spanned) { Spanned sp = (Spanned) text; for (Gap g : sp.getSpans(start, Math.max(start, end - 1), Gap.class)) { if (start <= sp.getSpanStart(g)) from += g.before; if (end >= sp.getSpanEnd(g)) to -= g.after; } }
            int old = p.getColor(); Paint.Style style = p.getStyle(); p.setStyle(Paint.Style.FILL); p.setColor((color & 0x00ffffff) | 0x14000000); c.drawRect(left, from, right, Math.max(from, to), p); p.setColor(old); p.setStyle(style);
        }
        final int color, stripe, gap; Quote(int c) { this(c, 3, 10); } Quote(int c, int stripe, int gap) { color = c; this.stripe = stripe; this.gap = gap; }
        int getColor() { return color; }
        @Override public int getLeadingMargin(boolean first) { return stripe + gap; }
        @Override public void drawLeadingMargin(Canvas c, Paint p, int x, int dir, int top, int baseline, int bottom, CharSequence text, int start, int end, boolean first, Layout layout) {
            Paint.Style style = p.getStyle(); int old = p.getColor();
            p.setStyle(Paint.Style.FILL); p.setColor(color);
            int from = top, to = bottom; // the room a Gap adds before or after the block is left without the stripe
            if (text instanceof Spanned) { Spanned sp = (Spanned) text; for (Gap g : sp.getSpans(start, Math.max(start, end - 1), Gap.class)) { if (start <= sp.getSpanStart(g)) from += g.before; if (end >= sp.getSpanEnd(g)) to -= g.after; } }
            c.drawRect(x, from, x + dir * stripe, Math.max(from, to), p);
            p.setStyle(style); p.setColor(old);
        }
    }
    static final class Align extends AlignmentSpan.Standard implements Mine { Align(Layout.Alignment a) { super(a); } }
    static final class Margin extends LeadingMarginSpan.Standard implements Mine { Margin(int px) { super(px); } }
    static final class Picture extends ImageSpan implements Mine { Picture(Bitmap b) { super(b, ImageSpan.ALIGN_BOTTOM); } }
    static final class Mono extends TypefaceSpan implements Mine { Mono() { super("monospace"); } }

    static final Pattern[] INLINE = {Pattern.compile("\\*\\*(.+?)\\*\\*"), Pattern.compile("__(.+?)__"), Pattern.compile("~~(.+?)~~"), Pattern.compile("==(.+?)=="), Pattern.compile("(?<![*\\w])\\*(?![\\s*])([^*\\n]+?)(?<!\\s)\\*(?![*\\w])"), Pattern.compile("\\{cor:(\\w+)\\}(.+?)\\{/cor\\}")};
    static final Pattern IMAGE = Pattern.compile("!\\[[^\\]]*\\]\\(note-img:([A-Za-z0-9._-]+)\\)"), AUDIO = Pattern.compile("\\[[^\\]]*\\]\\(note-audio:[A-Za-z0-9._-]+\\)");
    // 5.62 · one look while writing, as on Windows: the marks are hidden (not just faded) and the note is drawn as
    // it will be read — bullets, task boxes, lines, headings, quotes, colours, pictures and passages.
    /** Takes no room and draws nothing: a mark such as "**", "## " or "{cor:azul}". */
    static final class Hide extends ReplacementSpan implements Mine {
        @Override public int getSize(Paint p, CharSequence t, int s, int e, Paint.FontMetricsInt fm) { if (fm != null) p.getFontMetricsInt(fm); return 0; }
        @Override public void draw(Canvas c, CharSequence t, int s, int e, float x, int top, int y, int bottom, Paint p) {}
    }
    /** A mark drawn as a sign: "- " as •, "[ ] " as ☐ (a touch ticks it). */
    static final class Glyph extends ReplacementSpan implements Mine {
        final String sign; final int color; final boolean task; final int line;
        Glyph(String sign, int color, boolean task, int line) { this.sign = sign; this.color = color; this.task = task; this.line = line; }
        @Override public int getSize(Paint p, CharSequence t, int s, int e, Paint.FontMetricsInt fm) { if (fm != null) p.getFontMetricsInt(fm); return (int) Math.ceil(p.measureText(sign) * (task ? 1.15f : 1f) + p.measureText("  ")); }
        @Override public void draw(Canvas c, CharSequence t, int s, int e, float x, int top, int y, int bottom, Paint p) {
            int old = p.getColor(); float size = p.getTextSize(); boolean bold = p.isFakeBoldText();
            p.setColor(color); p.setFakeBoldText(true); if (task) p.setTextSize(size * 1.15f);
            c.drawText(sign, x, y, p); p.setColor(old); p.setTextSize(size); p.setFakeBoldText(bold);
        }
    }
    /** "---": a thin line across the page. */
    static final class Rule extends ReplacementSpan implements Mine {
        final int width, color; Rule(int width, int color) { this.width = width; this.color = color; }
        @Override public int getSize(Paint p, CharSequence t, int s, int e, Paint.FontMetricsInt fm) { if (fm != null) p.getFontMetricsInt(fm); return width; }
        @Override public void draw(Canvas c, CharSequence t, int s, int e, float x, int top, int y, int bottom, Paint p) {
            int old = p.getColor(); float stroke = p.getStrokeWidth(); p.setColor(color); p.setStrokeWidth(Math.max(1f, p.getTextSize() / 16f));
            float mid = (top + bottom) / 2f; c.drawLine(x + width * 0.08f, mid, x + width * 0.92f, mid, p); p.setColor(old); p.setStrokeWidth(stroke);
        }
    }
    /** 5.63: room before and after a quote block, so it does not touch the text below. */
    static final class Gap implements LineHeightSpan, android.text.style.UpdateLayout, Mine {
        final int before, after; Gap(int before, int after) { this.before = before; this.after = after; }
        private int ascent, top; private boolean opened;
        @Override public void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm) {
            Spanned s = (Spanned) text; int a = s.getSpanStart(this), z = s.getSpanEnd(this);
            // 5.102: Android measures the next line from this same height, so a reference in two lines got the room twice
            if (start <= a) opened = false; else if (opened) { if (fm.ascent == ascent) fm.ascent += before; if (fm.top == top) fm.top += before; opened = false; }
            if (start <= a && before > 0) { fm.ascent -= before; fm.top -= before; ascent = fm.ascent; top = fm.top; opened = true; }
            if (end >= z && after > 0) { fm.descent += after; fm.bottom += after; }
        }
    }
    /** A Bible passage written in the note (a touch shows it). */
    static final class Passage extends UnderlineSpan implements Mine { final BibleReferences.Reference ref; Passage(BibleReferences.Reference ref) { this.ref = ref; } }
    /** A voice recording (a touch plays it). */
    static final class Recording extends StyleSpan implements Mine { final String ref; Recording(String ref) { super(Typeface.BOLD); this.ref = ref; } }
    static final Pattern AUDIO_PARTS = Pattern.compile("\\[([^\\]]*)\\]\\(note-audio:([A-Za-z0-9._-]+)\\)");

    /** Styles an editable note in place; only this class's spans are touched, so typing and the keyboard are not disturbed. */
    static void style(Context c, Editable e, AppPalette p, int ink, int muted, int imageWidth) {
        for (Object o : e.getSpans(0, e.length(), Mine.class)) e.removeSpan(o);
        String text = e.toString();
        float d = c.getResources().getDisplayMetrics().density;
        int start = 0, number = 0, cols = 1; char role = 0; String[] all = text.split("\n", -1);
        for (int li = 0; li < all.length; li++) {
            String line = all[li], previous = li > 0 ? all[li - 1] : null, next = li + 1 < all.length ? all[li + 1] : null;
            int end = start + line.length(); char before = role; role = 0;
            if (NotepadText.tableRow(line)) { // 5.90: a tabela vê-se como tabela também a escrever; um toque abre as células
                boolean first = previous == null || !NotepadText.tableRow(previous), last = next == null || !NotepadText.tableRow(next);
                if (first) { cols = 1; for (int k = li; k < all.length && NotepadText.tableRow(all[k]); k++) if (!NotepadText.tableRule(all[k])) cols = Math.max(cols, NotepadText.cells(all[k]).size()); }
                List<String> cells = new ArrayList<>(); boolean rule = NotepadText.tableRule(line);
                if (!rule) for (String cell : NotepadText.cells(line)) cells.add(NotepadText.strip(cell));
                e.setSpan(new TableRow(cells, cols, first, last, rule, imageWidth, ink, muted, p.accent), start, end, 33);
                number++; start = end + 1; continue;
            }
            Matcher m = NotepadText.LINE.matcher(line);
            if (line.trim().equals("---")) { e.setSpan(new Rule(Math.max(1, imageWidth), (muted & 0x00ffffff) | 0x88000000), start, end, 33); number++; start = end + 1; continue; }
            if (m.matches()) {
                int indent = m.group(1).length(), at = start + indent;
                if (indent > 0) { e.setSpan(new Margin((int) (indent * 10 * d)), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); e.setSpan(new Hide(), start, at, 33); }
                if (m.group(2) != null) { int a = at, z = a + m.group(2).length(); e.setSpan(new Hide(), a, z, 33); e.setSpan(new Align(m.group(2).startsWith("[c") ? Layout.Alignment.ALIGN_CENTER : Layout.Alignment.ALIGN_OPPOSITE), start, end, 33); at = z; }
                String prefix = m.group(3) == null ? "" : m.group(3);
                if (!prefix.isEmpty()) {
                    int z = at + prefix.length();
                    if (prefix.startsWith("#")) { int level = prefix.trim().length(); e.setSpan(new Hide(), at, z, 33); if (z < end) { e.setSpan(new Size(level == 1 ? 1.55f : level == 2 ? 1.35f : level == 3 ? 1.2f : 1.08f), z, end, 33); e.setSpan(new Bold(), z, end, 33); if (level <= 2) e.setSpan(new Ink(level == 2 ? p.accent : ink), z, end, 33); } }
                    else if (prefix.startsWith(">")) {
                        e.setSpan(new Hide(), at, z, 33); e.setSpan(new Quote(p.accent, Math.max(2, (int) (3 * d)), (int) (10 * d)), start, end, 33);
                        role = NotepadText.quoteRole(line.substring(z - start), before);
                        // 5.102: a passage and its version in bold and italics, its verses upright; any other quote in italics.
                        if (z < end) { if (role != 'b') e.setSpan(new Italic(), z, end, 33); if (role == 'h') e.setSpan(new Bold(), z, end, 33); e.setSpan(new Ink(muted), z, end, 33); }
                        // 5.63: no «» around the quoted text and room around the block.
                        if (z < end && line.charAt(z - start) == '«') e.setSpan(new Hide(), z, z + 1, 33);
                        if (end > z && line.charAt(line.length() - 1) == '»') e.setSpan(new Hide(), end - 1, end, 33);
                        boolean first = previous == null || !previous.trim().startsWith(">"), last = next == null || !next.trim().startsWith(">");
                        if ((first || last) && end > start) e.setSpan(new Gap(first ? (int) (8 * d) : 0, last ? (int) (22 * d) : 0), start, end, Spanned.SPAN_INCLUSIVE_INCLUSIVE);
                    }
                    else if (prefix.startsWith("[")) { boolean done = prefix.matches("\\[[xX]\\] "); e.setSpan(new Glyph(done ? "☑" : "☐", p.accent, true, number), at, z, 33); if (done && z < end) { e.setSpan(new Strike(), z, end, 33); e.setSpan(new Ink(muted), z, end, 33); } }
                    else if (prefix.matches("[-•] ")) e.setSpan(new Glyph(indent >= 2 ? "◦" : "•", p.accent, false, number), at, z, 33);
                    else { e.setSpan(new Ink(p.accent), at, z, 33); e.setSpan(new Bold(), at, z, 33); }
                }
            }
            Matcher img = IMAGE.matcher(line);
            if (img.find()) { Bitmap b = bitmap(c, img.group(1), imageWidth); if (b != null) e.setSpan(new Picture(b), start + img.start(), start + img.end(), 33); }
            Matcher au = AUDIO_PARTS.matcher(line);
            if (au.find()) { e.setSpan(new Hide(), start + au.start(), start + au.start(1), 33); e.setSpan(new Hide(), start + au.end(1), start + au.end(), 33); e.setSpan(new Ink(p.accent), start + au.start(1), start + au.end(1), 33); e.setSpan(new Recording(au.group(2)), start + au.start(1), start + au.end(1), 33); }
            for (int k = 0; k < INLINE.length; k++) {
                Matcher x = INLINE[k].matcher(line);
                while (x.find()) {
                    int a = start + x.start(), z = start + x.end(), g = k == 5 ? 2 : 1, ia = start + x.start(g), iz = start + x.end(g);
                    e.setSpan(new Hide(), a, ia, 33); e.setSpan(new Hide(), iz, z, 33);
                    Object span = k == 0 ? new Bold() : k == 1 ? new Under() : k == 2 ? new Strike() : k == 3 ? new Mark((p.accent & 0xffffff) | 0x44000000) : k == 4 ? new Italic() : new Ink(NotepadDoc.color(x.group(1)) == 0 ? ink : NotepadDoc.color(x.group(1)));
                    e.setSpan(span, ia, iz, 33);
                }
            }
            number++; start = end + 1;
        }
        // Passages (João 3:16…): in the accent colour, underlined; a touch shows them.
        for (BibleReferences.Reference r : BibleReferences.references(text)) {
            if (r.start < 0 || r.end > e.length()) continue;
            e.setSpan(new Passage(r), r.start, r.end, 33); e.setSpan(new Ink(p.accent), r.start, r.end, 33);
        }
    }
    /** What a touch at this place of the note means: a task box, a recording or a passage (null: just writing). */
    static Object touched(Spanned e, int offset) {
        if (offset < 0 || offset > e.length()) return null;
        for (TableRow t : e.getSpans(Math.max(0, offset - 1), Math.min(e.length(), offset + 1), TableRow.class)) if (e.getSpanStart(t) <= offset && e.getSpanEnd(t) >= offset) return t;
        for (Glyph g : e.getSpans(Math.max(0, offset - 1), Math.min(e.length(), offset + 1), Glyph.class)) if (g.task) return g;
        for (Recording r : e.getSpans(offset, Math.min(e.length(), offset + 1), Recording.class)) return r;
        for (Passage r : e.getSpans(offset, Math.min(e.length(), offset + 1), Passage.class)) return r;
        return null;
    }
    /** Backspace on a hidden mark removes the whole mark at once (one key, not several invisible ones). */
    static TextWatcher eraser() {
        return new TextWatcher() {
            int from = -1, to = -1; boolean busy;
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                from = to = -1; if (busy || count != 1 || after != 0 || !(s instanceof Spanned)) return;
                for (Hide h : ((Spanned) s).getSpans(start, start + 1, Hide.class)) { int a = ((Spanned) s).getSpanStart(h), z = ((Spanned) s).getSpanEnd(h); if (a <= start && z > start && z - a > 1) { from = a; to = z - 1; } }
            }
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable e) { if (from < 0 || busy) return; int a = from, z = Math.min(to, e.length()); from = -1; if (z > a) { busy = true; try { e.delete(a, z); } finally { busy = false; } } }
        };
    }

    // ---------------------------------------------------------------- reading view and PDF
    /** Clean text of a note: marks become styles. {@code actions} null for the PDF (no taps). */
    /** One row of a note's table, drawn as cells of equal width with lines round them; the first row is the header. */
    static final class TableRow extends ReplacementSpan implements Mine, LineHeightSpan {
        /** A mudança de linha no fim de "|---|" também tem altura: sem isto ficava uma linha vazia por baixo do cabeçalho. */
        @Override public void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm) { if (rule) fm.top = fm.ascent = fm.descent = fm.bottom = fm.leading = 0; }
        final List<String> cells; final int cols, width, ink, line, head; final boolean header, last, rule;
        private StaticLayout[] laid; private float laidSize;
        TableRow(List<String> cells, int cols, boolean header, boolean last, int width, int ink, int muted, int accent) { this(cells, cols, header, last, false, width, ink, muted, accent); }
        /** rule: a linha "|---|" que separa o cabeçalho (não ocupa altura). */
        TableRow(List<String> cells, int cols, boolean header, boolean last, boolean rule, int width, int ink, int muted, int accent) {
            this.cells = cells; this.cols = Math.max(1, cols); this.header = header; this.last = last; this.rule = rule; this.width = Math.max(200, width); this.ink = ink;
            this.line = (muted & 0x00ffffff) | 0x55000000; this.head = (accent & 0x00ffffff) | 0x1c000000;
        }
        /** 5.90: o texto comprido passa para a linha seguinte dentro da célula (até 6 linhas). */
        StaticLayout[] lay(Paint p) {
            if (laid != null && laidSize == p.getTextSize()) return laid;
            laidSize = p.getTextSize(); laid = new StaticLayout[cols]; float size = laidSize * .92f, pad = laidSize * .5f;
            for (int k = 0; k < cols; k++) {
                TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG); tp.setTextSize(size); tp.setColor(ink); tp.setTypeface(header ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.SANS_SERIF);
                String cell = k < cells.size() ? cells.get(k) : "";
                laid[k] = StaticLayout.Builder.obtain(cell, 0, cell.length(), tp, Math.max(1, (int) (width / (float) cols - 2 * pad))).setMaxLines(6).setEllipsize(TextUtils.TruncateAt.END).build();
            }
            return laid;
        }
        int rowHeight(Paint p) { int h = 0; for (StaticLayout l : lay(p)) h = Math.max(h, l.getHeight()); return Math.max(Math.round(p.getTextSize() * 2.2f), h + Math.round(p.getTextSize() * .9f)); }
        @Override public int getSize(Paint p, CharSequence t, int start, int end, Paint.FontMetricsInt fm) {
            if (fm != null) { int h = rule ? 0 : rowHeight(p), low = rule ? 0 : Math.round(p.getTextSize() * .3f); fm.ascent = fm.top = low - h; fm.descent = fm.bottom = low; fm.leading = 0; }
            return width;
        }
        @Override public void draw(Canvas c, CharSequence t, int start, int end, float x, int top, int y, int bottom, Paint p) {
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE); stroke.setStrokeWidth(Math.max(1f, p.getTextSize() / 18f)); stroke.setColor(line);
            float l = x + stroke.getStrokeWidth(), r = x + width - stroke.getStrokeWidth(), cw = (r - l) / cols;
            if (header) { fill.setColor(head); c.drawRect(l, top, r, bottom, fill); }
            if (!rule) c.drawLine(l, top, r, top, stroke);
            if (last) c.drawLine(l, bottom, r, bottom, stroke);
            for (int k = 0; k <= cols; k++) c.drawLine(l + k * cw, top, l + k * cw, bottom, stroke);
            if (rule) return;
            StaticLayout[] text = lay(p); float pad = p.getTextSize() * .5f;
            for (int k = 0; k < cols; k++) { c.save(); c.translate(l + k * cw + pad, top + Math.max(0, (bottom - top - text[k].getHeight()) / 2f)); text[k].draw(c); c.restore(); }
        }
    }
    /** 5.90 · Enquanto se escreve à volta de uma tabela, ela não se desfaz: apagar junto dela não lhe tira os traços, e escrever encostado passa para uma linha própria. */
    static TextWatcher tableGuard() {
        return new TextWatcher() {
            boolean busy; int at = -1, added; char lost; int mode;
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                mode = 0; if (busy) return; String text = s.toString();
                int a = NotepadText.lineStart(text, start), z = text.indexOf('\n', start); if (z < 0) z = text.length();
                boolean row = NotepadText.tableRow(text.substring(a, z));
                if (count == 1 && after == 0) {
                    if (!row) { // apagar a mudança de linha que fica por cima de uma tabela, com texto antes
                        return;
                    }
                    if (start < z) { mode = 1; }
                    else { int next = text.indexOf('\n', z + 1); if (next < 0) next = text.length(); if (z + 1 <= text.length() && !text.substring(Math.min(z + 1, text.length()), next).isEmpty()) mode = 1; }
                    at = start; lost = start < text.length() ? text.charAt(start) : '\n';
                } else if (count == 0 && after > 0 && row) { at = start; added = after; mode = start == z ? 2 : start == a ? 3 : 4; }
            }
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable e) {
                if (busy || mode == 0) return; int m = mode; mode = 0; busy = true;
                try {
                    if (m == 1) e.insert(Math.min(at, e.length()), String.valueOf(lost));
                    else if (m == 2 && at < e.length() && e.charAt(at) != '\n') e.insert(at, "\n");
                    else if (m == 3 && e.charAt(Math.min(e.length(), at + added) - 1) != '\n') e.insert(Math.min(e.length(), at + added), "\n");
                    else if (m == 4) e.delete(at, Math.min(e.length(), at + added));
                } finally { busy = false; }
            }
        };
    }
    static SpannableStringBuilder render(Context c, String body, int ink, int muted, int accent, float unit, int imageWidth, Actions actions) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        List<NotepadDoc.Block> blocks = NotepadDoc.parse(body);
        for (int i = 0; i < blocks.size(); i++) {
            NotepadDoc.Block b = blocks.get(i);
            int start = out.length();
            switch (b.kind) {
                case "image": {
                    Bitmap bmp = bitmap(c, b.ref, imageWidth);
                    if (bmp != null) { out.append("￼"); out.setSpan(new ImageSpan(c, bmp, ImageSpan.ALIGN_BOTTOM), start, start + 1, 33); }
                    else { out.append("[").append(b.label.isEmpty() ? "imagem" : b.label).append("]"); out.setSpan(new ForegroundColorSpan(muted), start, out.length(), 33); }
                    break;
                }
                case "audio": {
                    String label = b.label.replace("🎙", "").trim();
                    out.append("▶  🎙 ").append(label.isEmpty() ? "Gravação de voz" : label);
                    out.setSpan(new ForegroundColorSpan(accent), start, out.length(), 33); out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), 33);
                    if (actions != null) { final String ref = b.ref; out.setSpan(new ClickableSpan() { @Override public void onClick(View v) { actions.play(ref); } @Override public void updateDrawState(TextPaint ds) { ds.setColor(accent); ds.setUnderlineText(false); } }, start, out.length(), 33); }
                    break;
                }
                case "rule": out.append("────────────────────"); out.setSpan(new ForegroundColorSpan(muted), start, out.length(), 33); out.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER), start, out.length(), 33); break;
                case "table": {
                    int cols = 0; for (List<String> r : b.rows) cols = Math.max(cols, r.size());
                    int[] width = new int[cols];
                    List<List<String>> plain = new ArrayList<>();
                    for (List<String> r : b.rows) { List<String> pr = new ArrayList<>(); for (int k = 0; k < cols; k++) { String t = k < r.size() ? NotepadText.strip(r.get(k)) : ""; pr.add(t); width[k] = Math.max(width[k], t.length()); } plain.add(pr); }
                    // polish: a drawn table (cells, lines and a tinted header row) instead of "│" characters in monospace;
                    // the words stay in the text underneath, for copying and screen readers.
                    for (int r = 0; r < plain.size(); r++) {
                        if (r > 0) out.append('\n');
                        int rs = out.length();
                        out.append(String.join(" | ", plain.get(r)).trim().isEmpty() ? " " : String.join(" | ", plain.get(r)));
                        out.setSpan(new TableRow(plain.get(r), cols, r == 0, r == plain.size() - 1, imageWidth, ink, muted, accent), rs, out.length(), 33);
                    }
                    break;
                }
                default: {
                    String lead = "";
                    if (b.kind.equals("bullet")) lead = (b.level % 2 == 0 ? "•" : "◦") + "  ";
                    else if (b.kind.equals("number")) lead = b.number + ".  ";
                    else if (b.kind.equals("task")) lead = b.done ? "☑  " : "☐  ";
                    out.append(lead);
                    if (b.kind.equals("task")) {
                        out.setSpan(new ForegroundColorSpan(accent), start, start + 1, 33); out.setSpan(new RelativeSizeSpan(1.15f), start, start + 1, 33);
                        if (actions != null) { final int line = b.line; out.setSpan(new ClickableSpan() { @Override public void onClick(View v) { actions.toggle(line); } @Override public void updateDrawState(TextPaint ds) { ds.setColor(accent); ds.setUnderlineText(false); } }, start, start + 1, 33); }
                    } else if (!lead.isEmpty()) out.setSpan(new ForegroundColorSpan(accent), start, start + lead.length(), 33);
                    int textStart = out.length();
                    for (NotepadDoc.Run r : b.shown()) {
                        int a = out.length(); out.append(r.text); int z = out.length();
                        if (r.bold) out.setSpan(new StyleSpan(Typeface.BOLD), a, z, 33);
                        if (r.italic) out.setSpan(new StyleSpan(Typeface.ITALIC), a, z, 33);
                        if (r.underline) out.setSpan(new UnderlineSpan(), a, z, 33);
                        if (r.strike) out.setSpan(new StrikethroughSpan(), a, z, 33);
                        if (r.mark) out.setSpan(new BackgroundColorSpan((accent & 0xffffff) | 0x44000000), a, z, 33);
                        if (r.color != 0) out.setSpan(new ForegroundColorSpan(r.color), a, z, 33);
                    }
                    if (b.kind.matches("h[1-4]")) { int level = b.kind.charAt(1) - '0'; out.setSpan(new RelativeSizeSpan(level == 1 ? 1.55f : level == 2 ? 1.35f : level == 3 ? 1.18f : 1.08f), start, out.length(), 33); out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), 33); }
                    if (b.kind.equals("quote")) { out.setSpan(new QuoteSpan(accent), start, out.length(), 33); if (b.quote == 'q') out.setSpan(new StyleSpan(Typeface.ITALIC), start, out.length(), 33); }
                    if (b.kind.equals("task") && b.done) { out.setSpan(new StrikethroughSpan(), textStart, out.length(), 33); out.setSpan(new ForegroundColorSpan(muted), textStart, out.length(), 33); }
                }
            }
            if (b.align != 'l') out.setSpan(new AlignmentSpan.Standard(b.align == 'c' ? Layout.Alignment.ALIGN_CENTER : Layout.Alignment.ALIGN_OPPOSITE), start, out.length(), 33);
            int margin = (int) (unit * (b.level * 18 + (b.kind.equals("bullet") || b.kind.equals("number") || b.kind.equals("task") ? 4 : 0)));
            if (margin > 0 && out.length() > start) out.setSpan(new LeadingMarginSpan.Standard(margin, margin + (int) (unit * (b.kind.equals("number") ? 18 : b.kind.equals("p") ? 0 : 16))), start, out.length(), 33);
            if (i < blocks.size() - 1) out.append('\n');
        }
        return out;
    }

    /** A4 PDF of a note: title, styled text, lists, tables and pictures, page numbers at the foot. */
    static void pdf(Context c, String title, String body, OutputStream target) throws IOException { pdf(c, title, body, target, 0); }
    static void pdf(Context c, String title, String body, OutputStream target, int spacing) throws IOException {
        int pageW = 595, pageH = 842, margin = 54, width = pageW - margin * 2;
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG); paint.setTextSize(11.5f); paint.setColor(0xff1f1f1f);
        SpannableStringBuilder text = new SpannableStringBuilder();
        if (title != null && !title.trim().isEmpty()) { text.append(title.trim()).append("\n\n"); text.setSpan(new RelativeSizeSpan(1.9f), 0, title.trim().length(), 33); text.setSpan(new StyleSpan(Typeface.BOLD), 0, title.trim().length(), 33); }
        text.append(render(c, body, 0xff1f1f1f, 0xff777777, 0xff8a6a2a, 1f, width, null));
        // Pictures no taller than a page.
        for (ImageSpan span : text.getSpans(0, text.length(), ImageSpan.class)) {
            Drawable dr = span.getDrawable(); Rect r = dr.getBounds();
            if (r.height() > pageH - margin * 2 - 40) { int h = pageH - margin * 2 - 40, w = Math.max(1, r.width() * h / Math.max(1, r.height())); dr.setBounds(0, 0, w, h); }
        }
        StaticLayout layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, width).setLineSpacing(0, spacing > 0 ? Math.max(1f, Math.min(3f, spacing / 100f * 1.05f)) : 1.18f).setIncludePad(true).build();
        PdfDocument doc = new PdfDocument();
        try {
            int line = 0, number = 0, lines = layout.getLineCount();
            TextPaint foot = new TextPaint(Paint.ANTI_ALIAS_FLAG); foot.setTextSize(8.5f); foot.setColor(0xff8a8a8a); foot.setTextAlign(Paint.Align.CENTER);
            do {
                number++;
                PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, number).create());
                Canvas canvas = page.getCanvas();
                int top = layout.getLineTop(line), end = line, limit = pageH - margin * 2;
                while (end < lines && layout.getLineBottom(end) - top <= limit) end++;
                if (end == line) end = line + 1;
                int bottom = layout.getLineBottom(end - 1);
                canvas.save(); canvas.translate(margin, margin - top); canvas.clipRect(0, top, width, bottom); layout.draw(canvas); canvas.restore();
                canvas.drawText(number + "", pageW / 2f, pageH - 26, foot);
                doc.finishPage(page);
                line = end;
            } while (line < lines);
            doc.writeTo(target);
        } finally { doc.close(); }
    }
    private NotepadRender() {}
}
