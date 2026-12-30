package mz.bam.seeky.android;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Equalizador. 5.101: a linha passa sempre pelos pontos que se arrastam (é a curva que se ouve, já com os botões de
 * graves e agudos), as barras por trás acompanham a batida, cada predefinição mostra a sua forma, e mexer em qualquer
 * comando liga o equalizador. As mudanças chegam ao som enquanto se arrasta.
 */
public final class EqualizerActivity extends Activity {
    static final int ASK = 119;
    /** Os efeitos são aplicados fora do ecrã, um de cada vez, para arrastar não prender. */
    static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "seeky-equalizador"); t.setDaemon(true); return t; });

    AudioEffects.Settings s;
    AppPalette look;
    int panel;
    EqView eq;
    LinearLayout presets, knobs;
    HorizontalScrollView presetScroll;
    TextView status;
    Switch power, live;
    final SoundLevels levels = new SoundLevels();
    final Handler main = new Handler(Looper.getMainLooper());
    boolean waiting;
    final Runnable push = () -> { waiting = false; AudioEffects.store(this, s); Context app = getApplicationContext(); WORK.execute(() -> AudioEffects.apply(app)); };

    static void open(Context c) {
        try { c.startActivity(new Intent(c, EqualizerActivity.class).addFlags(c instanceof Activity ? 0 : Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { AppDiagnostics.record(c, "equalizer-open", e); }
    }

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(AppLanguage.wrap(c)); }

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    TextView label(String text, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(AppLanguage.text(this, text));
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(ThemeStyle.BOLD);
        return t;
    }

    GradientDrawable round(int color, float r) { GradientDrawable g = new LiquidShape(); g.setColor(color); g.setCornerRadius(dp(r)); return g; }

    /** Guarda e aplica já, no máximo vinte vezes por segundo: ouve-se a mudança enquanto o dedo se move. */
    void changed(boolean custom) {
        if (custom && !"Personalizado".equals(s.preset)) { s.preset = "Personalizado"; buildPresets(); }
        if (!waiting) { waiting = true; main.postDelayed(push, 50); }
        eq.invalidate();
    }

    /** Mexer num comando com tudo desligado liga o equalizador: ninguém arrasta uma banda para não ouvir nada. */
    void wake() { if (!s.enabled) power.setChecked(true); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        s = AudioEffects.load(this);
        look = CoverArt.night(this);
        panel = CoverArt.panel(look);
        SystemBars.paint(this, look.bg, look.bg);
        ScrollView scroll = new ScrollView(this);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(look.bg));
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, dp(6), 0, dp(24));
        scroll.addView(root);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(4), 0, dp(18), 0);
        FrameLayout back = new FrameLayout(this);
        back.addView(new Icons(this, "back", look.ink), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        back.setOnClickListener(v -> finish());
        back.setContentDescription(AppLanguage.text(this, "Voltar"));
        Motion.touch(back);
        top.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = label("Equalizador", 21, look.ink, false);
        ThemeStyle.title(title, 21);
        title.setTextColor(look.ink);
        title.setPadding(dp(6), 0, 0, 0);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        power = toggle(s.enabled, on -> {
            s.enabled = on;
            power.setText(AppLanguage.text(this, on ? "Ligado" : "Desligado"));
            dim();
            buildPresets();
            changed(false);
        });
        power.setText(AppLanguage.text(this, s.enabled ? "Ligado" : "Desligado"));
        power.setTextColor(look.muted);
        power.setTextSize(13);
        power.setSwitchPadding(dp(8));
        top.addView(power, new LinearLayout.LayoutParams(-2, dp(48)));
        root.addView(top);

        status = label("", 12.5f, look.muted, false);
        status.setPadding(dp(20), dp(2), dp(20), 0);
        root.addView(status);

        presetScroll = PlusUi.fade(new HorizontalScrollView(this));
        presetScroll.setHorizontalScrollBarEnabled(false);
        presetScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        presets = new LinearLayout(this);
        presets.setPadding(dp(16), dp(14), dp(10), dp(10));
        presetScroll.addView(presets);
        root.addView(presetScroll);

        eq = new EqView(this);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, dp(276));
        ep.setMargins(dp(10), dp(4), dp(10), 0);
        root.addView(eq, ep);

        knobs = new LinearLayout(this);
        knobs.setPadding(dp(8), dp(12), dp(8), dp(4));
        knob("Graves", 0, 100, s.bass, v -> s.bass = v, v -> (v > 0 ? "+" : "") + Math.round(AudioEffects.bassDb(v)) + " dB");
        knob("Agudos", -100, 100, Math.round(s.treble / 12f * 100), v -> s.treble = v * 12f / 100f, v -> (v > 0 ? "+" : "") + Math.round(v * 12f / 100f) + " dB");
        knob("Virtualização", 0, 100, s.virtualizer, v -> s.virtualizer = v, v -> v + "%");
        knob("Volume extra", 0, 100, s.boost, v -> s.boost = v, v -> (v > 0 ? "+" : "") + Math.round(v * .12f) + " dB");
        root.addView(knobs);
        dim();
        buildPresets();

        AudioManager am = getSystemService(AudioManager.class);
        int max = am == null ? 15 : am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        LinearLayout group = group(root, "Volume e balanço");
        group.addView(slider("Volume", 0, max, am == null ? 0 : am.getStreamVolume(AudioManager.STREAM_MUSIC), v -> { if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0); }, v -> Math.round(v * 100f / Math.max(1, max)) + "%"));
        group.addView(slider("Pré-amplificação", -24, 24, Math.round(s.preamp * 2), v -> { s.preamp = v / 2f; wake(); changed(false); }, v -> (v > 0 ? "+" : "") + decibels(v / 2f) + " dB"));
        group.addView(slider("Balanço", -100, 100, s.balance, v -> { s.balance = Math.abs(v) < 5 ? 0 : v; changed(false); }, v -> Math.abs(v) < 5 ? "Ao centro" : v < 0 ? "E " + (-v) + "%" : "D " + v + "%"));

        group = group(root, "Opções");
        option(group, "Volume equilibrado", "Ao reforçar bandas, o nível desce um pouco: a batida fica limpa", toggle(s.level, on -> { s.level = on; changed(false); }));
        option(group, "Limitador", "Apanha os picos e evita a distorção com o volume alto", toggle(s.limiter, on -> { s.limiter = on; changed(false); }));
        live = toggle(liveOn(), this::live);
        option(group, "Barras ao ritmo da música", "O Android pede a autorização do microfone para isto; o Seeky não grava nada", live);

        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(dp(20), dp(18), dp(20), 0);
        actions.addView(button("Guardar predefinição", true, v -> saveCustom()), new LinearLayout.LayoutParams(0, dp(48), 1.35f));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(0, dp(48), 1);
        gap.leftMargin = dp(10);
        actions.addView(button("Repor tudo", false, v -> reset()), gap);
        root.addView(actions);
        refreshStatus();
        setContentView(scroll);
    }

    /** Desligado: as bandas e os botões ficam apagados, mas continuam a aceitar o toque. */
    void dim() { float a = s.enabled ? 1 : .42f; eq.setAlpha(a); knobs.setAlpha(a); }

    static String decibels(float v) { return v == (int) v ? String.valueOf((int) v) : String.format(Locale.ROOT, "%.1f", v).replace('.', ','); }

    void refreshStatus() {
        String text = AudioEffects.session == 0 ? AppLanguage.text(this, "Toque uma música no Seeky para ouvir as alterações em tempo real.")
                : AudioEffects.problem.isEmpty() ? AppLanguage.text(this, "Aplicado à música que está a tocar.")
                : AppLanguage.text(this, "Este telefone não suporta:") + " " + AudioEffects.problem + ". " + AppLanguage.text(this, "Os outros efeitos continuam activos.");
        status.setText(text);
    }

    LinearLayout group(LinearLayout root, String name) {
        TextView t = label(name, 15, look.ink, true);
        t.setPadding(dp(20), dp(20), dp(20), dp(8));
        root.addView(t);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(6), dp(16), dp(6));
        box.setBackground(round(panel, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(14), 0, dp(14), 0);
        root.addView(box, lp);
        return box;
    }

    TextView button(String text, boolean primary, View.OnClickListener click) {
        TextView b = label(text, 14, primary ? look.onAccent : look.ink, true);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setBackground(round(primary ? look.accent : ThemeColors.blend(panel, look.ink, .07f), 24));
        b.setOnClickListener(click);
        Motion.touch(b);
        return b;
    }

    interface IntSet { void set(int v); }
    interface Format { String text(int v); }
    interface Flip { void set(boolean on); }

    Switch toggle(boolean on, Flip flip) {
        Switch w = new Switch(this);
        w.setChecked(on);
        tint(w);
        w.setOnCheckedChangeListener((b, now) -> { tint(w); flip.set(now); });
        return w;
    }
    void tint(Switch w) {
        w.setThumbTintList(android.content.res.ColorStateList.valueOf(w.isChecked() ? look.accent : look.muted));
        w.setTrackTintList(android.content.res.ColorStateList.valueOf((w.isChecked() ? look.accent : look.muted) & 0xffffff | 0x66000000));
    }

    void option(LinearLayout box, String name, String about, Switch toggle) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(dp(60));
        line.setPadding(0, dp(6), 0, dp(6));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(label(name, 14.5f, look.ink, false));
        TextView small = label(about, 12, look.muted, false);
        small.setPadding(0, dp(1), dp(10), 0);
        texts.addView(small);
        line.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        toggle.setContentDescription(AppLanguage.text(this, name));
        line.addView(toggle, new LinearLayout.LayoutParams(-2, dp(48)));
        line.setOnClickListener(v -> toggle.toggle());
        box.addView(line);
    }

    /** Nome e valor por cima, barra a toda a largura por baixo. */
    View slider(String name, int min, int max, int value, IntSet set, Format format) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(8), 0, 0);
        LinearLayout line = new LinearLayout(this);
        line.addView(label(name, 14.5f, look.ink, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView v = label(format.text(value), 13, look.muted, true);
        line.addView(v);
        box.addView(line);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        CoverArt.slider(bar, look);
        bar.setContentDescription(AppLanguage.text(this, name));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean user) { v.setText(AppLanguage.text(EqualizerActivity.this, format.text(p + min))); if (user) set.set(p + min); }
            public void onStartTrackingTouch(SeekBar b) { b.getParent().requestDisallowInterceptTouchEvent(true); }
            public void onStopTrackingTouch(SeekBar b) {}
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(40));
        bp.leftMargin = bp.rightMargin = -dp(8);
        box.addView(bar, bp);
        box.setClipChildren(false);
        return box;
    }

    // ---- predefinições ----

    void buildPresets() {
        presets.removeAllViews();
        if ("Personalizado".equals(s.preset)) presets.addView(chip("Personalizado", s.gains, false));
        for (Map.Entry<String, float[]> e : AudioEffects.custom(this).entrySet()) presets.addView(chip(e.getKey(), e.getValue(), true));
        for (Map.Entry<String, float[]> e : AudioEffects.PRESETS.entrySet()) presets.addView(chip(e.getKey(), e.getValue(), false));
        /* a escolhida fica à vista */
        presetScroll.post(() -> { for (int i = 0; i < presets.getChildCount(); i++) { View v = presets.getChildAt(i); if (v.isSelected()) presetScroll.scrollTo(Math.max(0, v.getLeft() - (presetScroll.getWidth() - v.getWidth()) / 2), 0); } });
    }

    TextView chip(String name, float[] gains, boolean own) {
        boolean chosen = name.equals(s.preset), on = chosen && s.enabled;
        TextView t = label(name, 13, on ? look.onAccent : look.ink, true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(42));
        t.setPadding(dp(13), 0, dp(16), 0);
        GradientDrawable bg = round(on ? look.accent : panel, 21);
        if (chosen && !on) bg.setStroke(dp(1.5f), look.accent);
        t.setBackground(bg);
        Shape shape = new Shape(gains, on ? look.onAccent : look.accent);
        shape.setBounds(0, 0, dp(26), dp(16));
        t.setCompoundDrawables(shape, null, null, null);
        t.setCompoundDrawablePadding(dp(9));
        t.setSelected(chosen);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = dp(8);
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> { s.gains = gains.clone(); s.preset = name; wake(); buildPresets(); changed(false); });
        if (own) t.setOnLongClickListener(v -> {
            new UiDialog.Builder(this).setTitle(name).setMessage("Apagar esta predefinição?").setPositiveButton("Apagar", (d, w) -> { AudioEffects.removeCustom(this, name); if (name.equals(s.preset)) s.preset = "Personalizado"; buildPresets(); changed(false); }).setNegativeButton("Cancelar", null).show();
            return true;
        });
        Motion.touch(t);
        return t;
    }

    /** A forma da predefinição em miniatura: vê-se o que faz antes de tocar. */
    static final class Shape extends Drawable {
        final float[] gains;
        final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        Shape(float[] gains, int color) { this.gains = gains; line.setColor(color); line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND); }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            line.setStrokeWidth(b.height() * .125f);
            Path p = new Path();
            for (int i = 0; i <= 24; i++) {
                float f = (float) (31 * Math.pow(16000 / 31d, i / 24d)), y = b.exactCenterY() - AudioEffects.response(gains, f) / 9f * b.height() * .45f, x = b.left + b.width() * i / 24f;
                y = Math.max(b.top, Math.min(b.bottom, y));
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            c.drawPath(p, line);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    void saveCustom() {
        EditText name = new EditText(this);
        name.setHint(AppLanguage.text(this, "Nome (ex.: Carro, Auscultadores)"));
        name.setSingleLine(true);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(6), dp(20), 0);
        box.addView(name, new LinearLayout.LayoutParams(-1, -2));
        new UiDialog.Builder(this).setTitle("Guardar predefinição").setView(box).setPositiveButton("Guardar", (d, w) -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) return;
            /* guarda o que se ouve: as bandas já com os botões de graves e agudos */
            AudioEffects.saveCustom(this, n, AudioEffects.effective(s));
            s.gains = AudioEffects.effective(s);
            s.bass = 0;
            s.treble = 0;
            s.preset = n;
            ((Knob) knobs.getChildAt(0)).value = 0;
            ((Knob) knobs.getChildAt(1)).value = 0;
            for (int i = 0; i < 2; i++) knobs.getChildAt(i).invalidate();
            buildPresets();
            changed(false);
        }).setNegativeButton("Cancelar", null).show();
    }

    void reset() {
        main.removeCallbacks(push);
        waiting = false;
        s = new AudioEffects.Settings();
        AudioEffects.save(this, s);
        recreate();
    }

    // ---- barras ao ritmo ----

    boolean liveOn() { return AudioEffects.prefs(this).getBoolean("live", true) && SoundLevels.allowed(this); }

    void live(boolean on) {
        AudioEffects.prefs(this).edit().putBoolean("live", on).apply();
        if (on && !SoundLevels.allowed(this)) { requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, ASK); return; }
        listen();
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (code != ASK) return;
        if (SoundLevels.allowed(this)) listen(); else live.setChecked(false);
    }

    final Runnable beat = new Runnable() {
        public void run() {
            if (!levels.read()) { eq.invalidate(); return; }
            eq.invalidate();
            main.postDelayed(this, 33);
        }
    };

    void listen() {
        main.removeCallbacks(beat);
        levels.stop();
        if (liveOn() && Motion.enabled(this) && levels.start(this, AudioEffects.session)) main.post(beat); else eq.invalidate();
    }

    @Override protected void onResume() { super.onResume(); if (status != null) { refreshStatus(); listen(); } }
    @Override protected void onPause() { main.removeCallbacks(beat); levels.stop(); if (waiting) { main.removeCallbacks(push); push.run(); } super.onPause(); }

    // ---- bandas ----

    /** As dez bandas: a curva, os pontos que se arrastam em cima dela e, por trás, o som a passar. */
    final class EqView extends View {
        final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG), curve = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        int dragging = -1;
        float last;
        final float d;

        EqView(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            text.setTextSize(11 * c.getResources().getDisplayMetrics().scaledDensity);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            curve.setColor(look.accent);
            curve.setStyle(Paint.Style.STROKE);
            curve.setStrokeWidth(3 * d);
            curve.setStrokeJoin(Paint.Join.ROUND);
            curve.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeCap(Paint.Cap.ROUND);
            setContentDescription(AppLanguage.text(c, "Equalizador de 10 bandas"));
        }

        float top() { return 30 * d; }
        float bottom() { return getHeight() - 32 * d; }
        float left() { return 30 * d; }
        float column(int i) { return left() + (getWidth() - left() - 4 * d) * (i + .5f) / 10f; }
        float y(float db) { return top() + (bottom() - top()) * (AudioEffects.MAX_DB - db) / (2 * AudioEffects.MAX_DB); }
        float db(float y) { float v = AudioEffects.MAX_DB - (y - top()) / (bottom() - top()) * 2 * AudioEffects.MAX_DB; return Math.max(-AudioEffects.MAX_DB, Math.min(AudioEffects.MAX_DB, Math.round(v * 2) / 2f)); }

        @Override protected void onDraw(Canvas c) {
            float[] g = AudioEffects.effective(s);
            float right = getWidth() - 4 * d, wide = (right - left()) / 10;
            if (levels.running()) for (int i = 0; i < 10; i++) {
                float h = (bottom() - top()) * levels.bars[i], x = column(i);
                fill.setShader(null);
                fill.setColor(look.accent & 0xffffff | 0x2e000000);
                if (h > 2 * d) c.drawRoundRect(x - wide * .36f, bottom() - h, x + wide * .36f, bottom(), 5 * d, 5 * d, fill);
            }
            text.setTextAlign(Paint.Align.RIGHT);
            text.setColor(look.muted);
            line.setStrokeWidth(Math.max(1, d * .8f));
            for (int step = -12; step <= 12; step += 6) {
                line.setColor(look.ink & 0xffffff | (step == 0 ? 0x4d000000 : 0x1a000000));
                c.drawLine(left() + 4 * d, y(step), right, y(step), line);
                if (step % 12 == 0) c.drawText(step > 0 ? "+" + step : step < 0 ? "−" + -step : "0", left() - 5 * d, y(step) + 4 * d, text);
            }
            text.setTextAlign(Paint.Align.CENTER);
            Path path = new Path(), area = new Path();
            float x0 = column(0), x1 = column(9);
            area.moveTo(x0, y(0));
            int steps = 120;
            for (int k = 0; k <= steps; k++) {
                float along = k * 9f / steps, x = x0 + (x1 - x0) * k / steps;
                int i = Math.min(8, (int) along);
                float f = (float) (AudioEffects.FREQ[i] * Math.pow(AudioEffects.FREQ[i + 1] / (double) AudioEffects.FREQ[i], along - i)), yy = y(AudioEffects.response(g, f));
                if (k == 0) path.moveTo(x, yy); else path.lineTo(x, yy);
                area.lineTo(x, yy);
            }
            area.lineTo(x1, y(0));
            area.close();
            int strong = look.accent & 0xffffff | 0x59000000, weak = look.accent & 0xffffff | 0x05000000;
            fill.setShader(new LinearGradient(0, top(), 0, bottom(), new int[]{strong, weak, strong}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(area, fill);
            fill.setShader(null);
            for (int i = 0; i < 10; i++) {
                float x = column(i);
                line.setStrokeWidth(3 * d);
                line.setColor(look.ink & 0xffffff | 0x14000000);
                c.drawLine(x, top(), x, bottom(), line);
                if (Math.abs(g[i]) > .1f) { line.setColor(look.accent & 0xffffff | 0x80000000); c.drawLine(x, y(0), x, y(g[i]), line); }
            }
            c.drawPath(path, curve);
            for (int i = 0; i < 10; i++) {
                float x = column(i), yy = y(g[i]);
                boolean held = dragging == i;
                if (held) { dot.setColor(look.accent & 0xffffff | 0x40000000); c.drawCircle(x, yy, 19 * d, dot); }
                dot.setColor(look.bg);
                c.drawCircle(x, yy, (held ? 12 : 10) * d, dot);
                dot.setColor(held ? look.ink : look.accent);
                c.drawCircle(x, yy, (held ? 9.5f : 7.5f) * d, dot);
                float v = Math.round(g[i] * 2) / 2f;
                text.setColor(held ? look.ink : look.muted);
                if (held || v != 0) c.drawText((v > 0 ? "+" : v < 0 ? "−" : "") + decibels(Math.abs(v)), x, top() - 14 * d, text);
                text.setColor(held ? look.ink : look.muted);
                c.drawText(AudioEffects.LABELS[i], x, getHeight() - 9 * d, text);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    float best = Float.MAX_VALUE;
                    for (int i = 0; i < 10; i++) { float dd = Math.abs(column(i) - x); if (dd < best) { best = dd; dragging = i; } }
                    last = AudioEffects.effective(s)[dragging];
                    getParent().requestDisallowInterceptTouchEvent(true);
                    wake();
                }
                case MotionEvent.ACTION_MOVE:
                    if (dragging < 0) return false;
                    set(dragging, db(e.getY()));
                    return true;
                default:
                    dragging = -1;
                    invalidate();
                    return true;
            }
        }

        /** O ponto fica onde o dedo o pôs; o que os botões de graves e agudos já dão é descontado da banda. */
        void set(int band, float value) {
            float knob = AudioEffects.bassDb(s.bass) * AudioEffects.BASS_WEIGHT[band] + s.treble * AudioEffects.TREBLE_WEIGHT[band];
            if (value != last && (value == 0 || Math.abs(value) == AudioEffects.MAX_DB)) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            last = value;
            s.gains[band] = value - knob;
            changed(true);
        }
    }

    // ---- botões rotativos ----

    interface Label { String text(int v); }

    void knob(String name, int min, int max, int value, IntSet set, Label format) { knobs.addView(new Knob(this, name, min, max, value, set, format), new LinearLayout.LayoutParams(0, dp(116), 1)); }

    /** Botão rotativo: arrasta-se para cima e para baixo; toque duplo volta a zero. O valor fica ao centro, o nome por baixo. */
    final class Knob extends View {
        final String name;
        final int min, max;
        int value;
        final IntSet set;
        final Label format;
        final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG), body = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
        float lastY;
        long lastTap;
        final float d, sp;

        Knob(Context c, String name, int min, int max, int value, IntSet set, Label format) {
            super(c);
            this.name = AppLanguage.text(c, name);
            this.min = min; this.max = max; this.value = Math.max(min, Math.min(max, value)); this.set = set; this.format = format;
            d = c.getResources().getDisplayMetrics().density;
            sp = c.getResources().getDisplayMetrics().scaledDensity;
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeCap(Paint.Cap.ROUND);
            text.setTextAlign(Paint.Align.CENTER);
            setContentDescription(this.name);
            setFocusable(true);
        }

        void fitText(String s, float size, float room) { text.setTextSize(size * sp); float w = text.measureText(s); if (w > room) text.setTextSize(size * sp * room / w); }

        @Override protected void onDraw(Canvas c) {
            float size = Math.min(getWidth() - 12 * d, getHeight() - 30 * d), cx = getWidth() / 2f, r = size / 2f, cy = 4 * d + r, ring = r - 4 * d;
            RectF box = new RectF(cx - ring, cy - ring, cx + ring, cy + ring);
            arc.setStrokeWidth(4.5f * d);
            arc.setColor(look.ink & 0xffffff | 0x24000000);
            c.drawArc(box, 135, 270, false, arc);
            float zero = min < 0 ? .5f : 0, t = (value - min) / (float) (max - min);
            arc.setColor(look.accent);
            if (Math.abs(t - zero) > .004f) c.drawArc(box, 135 + 270 * Math.min(zero, t), 270 * Math.abs(t - zero), false, arc);
            float inner = ring - 9 * d;
            body.setShader(new LinearGradient(0, cy - inner, 0, cy + inner, ThemeColors.blend(panel, look.ink, .16f), ThemeColors.blend(panel, look.ink, .03f), Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, inner, body);
            body.setShader(null);
            /* o ponteiro anda no aro, fora do número */
            double ang = Math.toRadians(135 + 270 * t);
            float px = cx + (float) Math.cos(ang) * ring, py = cy + (float) Math.sin(ang) * ring;
            body.setColor(look.bg);
            c.drawCircle(px, py, 6.5f * d, body);
            body.setColor(look.ink);
            c.drawCircle(px, py, 4.5f * d, body);
            String shown = format.text(value);
            text.setColor(value == 0 ? look.muted : look.ink);
            text.setTypeface(ThemeStyle.BOLD);
            fitText(shown, 12.5f, inner * 1.7f);
            c.drawText(shown, cx, cy + text.getTextSize() * .36f, text);
            text.setColor(look.muted);
            text.setTypeface(Typeface.DEFAULT);
            fitText(name, 12, getWidth() - 4 * d);
            c.drawText(name, cx, cy + r + 18 * d, text);
        }

        void set(int v) {
            v = Math.max(min, Math.min(max, v));
            if (v == value) return;
            if (v == 0 || v == min || v == max) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            value = v;
            set.set(value);
            wake();
            changed(false);
            invalidate();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                lastY = e.getY();
                getParent().requestDisallowInterceptTouchEvent(true);
                if (e.getEventTime() - lastTap < 300) set(0);
                lastTap = e.getEventTime();
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                int step = Math.round((lastY - e.getY()) / (1.6f * d) * (max - min) / 100f);
                if (step != 0) { lastY = e.getY(); set(value + step); }
            }
            return true;
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(SeekBar.class.getName());
            info.setText(format.text(value));
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, min, max, value));
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }
        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) { set(value + (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : -1) * Math.max(1, (max - min) / 12)); return true; }
            return super.performAccessibilityAction(action, args);
        }
    }
}
