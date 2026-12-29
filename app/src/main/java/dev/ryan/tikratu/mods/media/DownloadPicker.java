package dev.ryan.tikratu.mods.media;

import android.app.Activity;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Panel «Guardar vídeo» (Tigrik gJHW.show + cgmP.start/again/calledOff): al descargar, en lugar de
 * guardar directamente, muestra todas las calidades del vídeo (resolución, códec, kbps, tamaño) y el
 * audio. Al elegir una calidad se vuelve a lanzar la descarga de TikTok con esa URL; al cancelar se
 * avisa al listener de TikTok con onCanceled para que cierre su progreso.
 */
final class DownloadPicker {
    private static final String TAG = "(TikRatu | PanelDescarga): ";
    private static final Map<Object, String> CHOSEN = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int[] STEPS = {144, 240, 360, 480, 540, 576, 720, 1080, 1440, 2160, 4320};
    private static final Pattern NAMED_LINES = Pattern.compile("(?:^|_)(\\d{3,4})p(?:_|$)");
    private static WeakReference<Activity> top = new WeakReference<>(null);
    private static boolean tracking;

    static final class Choice {
        final String address; final boolean audio; final int height; final String codec; final int kbps; final long size;
        Choice(String a, boolean au, int h, String c, int k, long s) { address = a; audio = au; height = h; codec = c; kbps = k; size = s; }
        String title() { return audio ? "Descargar audio" : "tikwm".equals(codec) ? "Original web" : height <= 0 ? "Calidad original" : height + "p"; }
        String detail() {
            StringBuilder sb = new StringBuilder();
            if (audio) sb.append("MP3");
            if (codec != null) sb.append(codec);
            if (kbps > 0) { if (sb.length() > 0) sb.append(" · "); sb.append(kbps).append(" kbps"); }
            return sb.toString();
        }
    }

    static void track() {
        if (tracking) return;
        tracking = true;
        try {
            XposedBridge.hookAllMethods(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) { top = new WeakReference<>((Activity) p.thisObject); }
            });
        } catch (Throwable t) {
            ModuleLog.line(TAG + "sin seguimiento de actividad: " + t);
        }
    }

    /** URL elegida en el panel para este protocolo (y la consume), o null. */
    static String chosen(Object protocol) {
        return CHOSEN.remove(protocol);
    }

    /** Muestra el panel. Devuelve true si se encarga (la llamada original debe omitirse). */
    static boolean show(final Object protocol, final Method start, final Object[] args, Object aweme) {
        final Activity act = top.get();
        if (act == null || act.isFinishing() || aweme == null) return false;
        final List<Choice> list = choices(aweme);
        if (list.isEmpty()) return false;
        final String author = author(aweme);
        Object aidObj = call(aweme, "getAid");
        final String aid = aidObj == null ? null : String.valueOf(aidObj);
        final boolean tikwm = aid != null && dev.ryan.tikratu.Xposed.RuntimeSettings.enabled(dev.ryan.tikratu.utils.Prefs.KEY_DOWNLOAD_TIKWM, true);
        act.runOnUiThread(() -> {
            try {
                sheet(act, list, tikwm ? aid : null, author, new Picked() {
                    @Override public void video(String url) {
                        CHOSEN.put(protocol, url);
                        try {
                            start.setAccessible(true);
                            start.invoke(protocol, args);
                        } catch (Throwable t) {
                            ModuleLog.line(TAG + "no se pudo iniciar la descarga: " + t);
                            CHOSEN.remove(protocol);
                            calledOff(protocol);
                        }
                    }
                    @Override public void audio(String url) {
                        calledOff(protocol);
                        saveAudio(act.getApplicationContext(), url, author);
                    }
                    @Override public void none() { calledOff(protocol); }
                });
            } catch (Throwable t) {
                ModuleLog.line(TAG + "panel: " + t);
                calledOff(protocol);
            }
        });
        return true;
    }

    interface Picked { void video(String url); void audio(String url); void none(); }

    // ---------- calidades (gJHW.choices) ----------

    static List<Choice> choices(Object aweme) {
        List<Choice> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Object video = call(aweme, "getVideo");
        if (video != null) {
            Object rates = call(video, "getBitRate");
            if (rates instanceof List) for (Object b : (List<?>) rates) if (b != null) add(out, seen, fromRate(b));
            add(out, seen, fromAddress(call(video, "getPlayAddrH264"), video, "H.264"));
            if (out.isEmpty()) add(out, seen, fromAddress(call(video, "getPlayAddr"), video, null));
            else taller(out, seen, video);
        }
        Collections.sort(out, (a, b) -> a.height != b.height ? b.height - a.height : b.kbps - a.kbps);
        if (out.isEmpty()) return out;
        List<Choice> all = new ArrayList<>(out);
        try {
            Object music = call(aweme, "getMusic");
            Object play = music == null ? null : call(music, "getPlayUrl");
            String u = first(play);
            if (u != null) all.add(new Choice(u, true, 0, null, 0, num(play, "getSize")));
        } catch (Throwable ignored) {
        }
        return all;
    }

    private static void add(List<Choice> l, Set<String> seen, Choice c) {
        if (c == null || "H.266".equals(c.codec) || !seen.add(c.address)) return;
        l.add(c);
    }

    private static Choice fromRate(Object b) {
        Object addr = call(b, "getPlayAddr");
        String u = first(addr);
        if (u == null) return null;
        int h = lines(key(addr), (int) num(addr, "getWidth"), (int) num(addr, "getHeight"));
        if (h <= 0) h = (int) num(b, "getVideoHeight");
        String codec = codecOf(key(addr), num(b, "isBytevc1") == 1 ? "H.265" : "H.264");
        if (u.toLowerCase(Locale.US).contains("bytevc2")) codec = "H.266";
        long size = num(b, "getSize");
        if (size <= 0) size = num(addr, "getSize");
        return new Choice(u, false, h, codec, (int) (num(b, "getBitRate") / 1000), size);
    }

    private static Choice fromAddress(Object addr, Object video, String codec) {
        String u = first(addr);
        if (u == null) return null;
        int w = (int) num(addr, "getWidth"), h = (int) num(addr, "getHeight");
        if (w <= 0 || h <= 0) { w = (int) num(video, "getWidth"); h = (int) num(video, "getHeight"); }
        String k = key(addr);
        String c = u.toLowerCase(Locale.US).contains("bytevc2") ? "H.266" : codecOf(k, codec);
        return new Choice(u, false, lines(k, w, h), c, 0, num(addr, "getSize"));
    }

    private static void taller(List<Choice> l, Set<String> seen, Object video) {
        try {
            Object dash = call(video, "hasDashBitrate");
            if (Boolean.TRUE.equals(dash)) return;
            int max = 0;
            for (Choice c : l) max = Math.max(max, c.height);
            Object[] addrs = {call(video, "getPlayAddrBytevc1"), call(video, "getPlayAddr")};
            String[] codecs = {"H.265", null};
            for (int i = 0; i < 2; i++) {
                Choice c = fromAddress(addrs[i], video, codecs[i]);
                if (c != null && c.height > max) {
                    int before = l.size();
                    add(l, seen, c);
                    if (l.size() > before) max = c.height;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    static String codecOf(String key, String def) {
        if (key != null) {
            String k = key.toLowerCase(Locale.US);
            if (k.contains("bytevc2") || k.contains("h266")) return "H.266";
            if (k.contains("bytevc1") || k.contains("h265") || k.contains("hevc")) return "H.265";
            if (k.contains("h264")) return "H.264";
        }
        return def;
    }

    static int lines(String key, int w, int h) {
        if (key != null) {
            Matcher m = NAMED_LINES.matcher(key);
            if (m.find()) try { return Integer.parseInt(m.group(1)); } catch (NumberFormatException ignored) { }
        }
        int side;
        if (w > 0 && h > 0) side = Math.min(w, h);
        else if (Math.max(w, h) <= 0) return 0;
        else side = Math.max(w, h) * 9 / 16;
        int best = side, diff = Integer.MAX_VALUE;
        for (int s : STEPS) { int d = Math.abs(s - side); if (d < diff) { best = s; diff = d; } }
        return diff * 100 <= (best << 3) ? best : side;
    }

    // ---------- cancelar (cgmP.calledOff) ----------

    static void calledOff(Object protocol) {
        CHOSEN.remove(protocol);
        try {
            Object listener = findOfType(protocol, "com.ss.android.socialbase.downloader.depend.AbsDownloadListener", 2);
            if (listener == null) return;
            Class<?> info = Class.forName("com.ss.android.socialbase.downloader.model.DownloadInfo", false, listener.getClass().getClassLoader());
            Object di = info.getConstructor().newInstance();
            try {
                Field f = info.getDeclaredField("savePath"); f.setAccessible(true);
                Activity a = top.get();
                f.set(di, a == null ? "" : a.getCacheDir().getAbsolutePath());
                Field n = info.getDeclaredField("name"); n.setAccessible(true); n.set(di, "tikratu_cancelled");
            } catch (Throwable ignored) {
            }
            listener.getClass().getMethod("onCanceled", info).invoke(listener, di);
        } catch (Throwable t) {
            ModuleLog.line(TAG + "no se pudo cancelar: " + t);
        }
    }

    private static Object findOfType(Object o, String type, int depth) {
        if (o == null || depth < 0) return null;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getType().isPrimitive() || Modifier.isStatic(f.getModifiers())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(o);
                    if (v == null) continue;
                    if (isA(v.getClass(), type)) return v;
                    if (depth > 0 && !(v instanceof String) && !(v instanceof java.util.Collection) && !(v instanceof Map) && !(v instanceof Context)) {
                        Object r = findOfType(v, type, depth - 1);
                        if (r != null) return r;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private static boolean isA(Class<?> c, String name) {
        for (; c != null; c = c.getSuperclass()) if (c.getName().equals(name)) return true;
        return false;
    }

    // ---------- audio (cgmP.saveAudio) ----------

    private static void saveAudio(final Context ctx, final String url, final String author) {
        final Handler main = new Handler(Looper.getMainLooper());
        main.post(() -> Toast.makeText(ctx, "Guardando audio…", Toast.LENGTH_SHORT).show());
        new Thread(() -> {
            String msg;
            try {
                String name = author + "_" + System.currentTimeMillis() + ".mp3";
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Music/TikTok");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = ctx.getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v);
                if (uri == null) throw new IllegalStateException("MediaStore");
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(30000);
                try (InputStream in = c.getInputStream(); OutputStream out = ctx.getContentResolver().openOutputStream(uri)) {
                    byte[] buf = new byte[65536]; int r;
                    while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
                }
                v.clear(); v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                ctx.getContentResolver().update(uri, v, null, null);
                msg = "Audio guardado en Music/TikTok";
            } catch (Throwable t) {
                ModuleLog.line(TAG + "audio: " + t);
                msg = "No se pudo guardar el audio";
            }
            final String m = msg;
            main.post(() -> Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show());
        }, "tikratu-audio").start();
    }

    // ---------- panel (gJHW.show) ----------

    /**
     * Algoritmo de TikTokDL (Tikwm.kt): la API pública de tikwm.com con hd=1 devuelve en "hdplay" la
     * versión original de la web, que suele tener más resolución que las que ofrece la app.
     */
    static Choice tikwm(String aid, String author) {
        try {
            String link = "https://www.tiktok.com/@" + author + "/video/" + aid;
            URL u = new URL("https://www.tikwm.com/api/?hd=1&url=" + java.net.URLEncoder.encode(link, "UTF-8"));
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
            StringBuilder sb = new StringBuilder();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192]; int r;
                while ((r = in.read(buf)) > 0) sb.append(new String(buf, 0, r, "UTF-8"));
            }
            org.json.JSONObject j = new org.json.JSONObject(sb.toString());
            if (j.optInt("code", -1) != 0) { ModuleLog.line(TAG + "tikwm: " + j.optString("msg")); return null; }
            org.json.JSONObject d = j.optJSONObject("data");
            if (d == null) return null;
            String hd = d.optString("hdplay", "");
            if (hd.isEmpty()) return null;
            if (!hd.startsWith("http")) hd = "https://www.tikwm.com" + hd;
            return new Choice(hd, false, 0, "tikwm", 0, d.optLong("hd_size", 0));
        } catch (Throwable t) {
            ModuleLog.line(TAG + "tikwm: " + t);
            return null;
        }
    }

    private static void sheet(Activity a, List<Choice> list, String tikwmAid, String author, Picked picked) {
        boolean dark = (a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        final int page = dark ? 0xFF000000 : 0xFFF2F2F7, card = dark ? 0xFF1C1C1E : 0xFFFFFFFF;
        final int text = dark ? 0xFFFFFFFF : 0xFF000000, sub = dark ? 0x99EBEBF5 : 0x993C3C43;
        final int accent = 0xFFFE2C55;
        final boolean[] done = {false};
        final Dialog d = new Dialog(a);
        Window w = d.getWindow();
        if (w != null) {
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setDimAmount(0.5f);
            w.setGravity(Gravity.BOTTOM);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);
        }
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(page);
        float r = dp(a, 12);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(bg);
        root.setPadding(0, 0, 0, dp(a, 16));

        FrameLayout handle = new FrameLayout(a);
        View bar = new View(a);
        GradientDrawable hb = new GradientDrawable(); hb.setColor(blend(page, text, 0.25f)); hb.setCornerRadius(dp(a, 2));
        bar.setBackground(hb);
        handle.addView(bar, new FrameLayout.LayoutParams(dp(a, 36), dp(a, 4), Gravity.CENTER));
        root.addView(handle, new LinearLayout.LayoutParams(-1, dp(a, 16)));

        FrameLayout header = new FrameLayout(a);
        TextView title = new TextView(a);
        title.setText("Guardar vídeo"); title.setTextColor(text); title.setTextSize(16); title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        TextView close = new TextView(a);
        close.setText("✕"); close.setTextColor(text); close.setTextSize(20); close.setGravity(Gravity.CENTER);
        close.setBackground(new RippleDrawable(ColorStateList.valueOf(blend(page, text, 0.15f)), null, null));
        close.setContentDescription("Cancelar");
        close.setOnClickListener(v -> d.cancel());
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(a, 44), dp(a, 44), Gravity.END | Gravity.CENTER_VERTICAL);
        clp.rightMargin = dp(a, 8);
        header.addView(close, clp);
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(a, 44)));

        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        LinearLayout videos = card(a, card), audios = card(a, card);
        boolean firstVideo = true;
        if (tikwmAid != null) {
            final TextView wait = new TextView(a);
            wait.setText("Buscando HD original…"); wait.setTextColor(sub); wait.setTextSize(15);
            wait.setGravity(Gravity.CENTER_VERTICAL);
            wait.setMinHeight(dp(a, 64)); wait.setPadding(dp(a, 56), 0, dp(a, 16), 0);
            videos.addView(wait, new LinearLayout.LayoutParams(-1, -2));
            View div0 = new View(a);
            div0.setBackgroundColor(blend(card, text, 0.08f));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, Math.max(1, dp(a, 0.5f)));
            dl.leftMargin = dp(a, 56);
            videos.addView(div0, dl);
            new Thread(() -> {
                final Choice hd = tikwm(tikwmAid, author);
                a.runOnUiThread(() -> {
                    int i = videos.indexOfChild(wait);
                    if (i < 0) return;
                    videos.removeViewAt(i);
                    if (hd == null) { videos.removeViewAt(i); return; }
                    videos.addView(row(a, hd, false, "HD original", card, text, sub, 0xFF25C26E, v -> {
                        if (done[0]) return;
                        done[0] = true;
                        d.dismiss();
                        picked.video(hd.address);
                    }), i);
                });
            }, "tikratu-tikwm").start();
        }
        for (final Choice c : list) {
            LinearLayout target = c.audio ? audios : videos;
            if (target.getChildCount() > 0) {
                View div = new View(a);
                div.setBackgroundColor(blend(card, text, 0.08f));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(a, 0.5f)));
                lp.leftMargin = dp(a, 56);
                target.addView(div, lp);
            }
            target.addView(row(a, c, !c.audio && firstVideo, null, card, text, sub, accent, v -> {
                if (done[0]) return;
                done[0] = true;
                d.dismiss();
                if (c.audio) picked.audio(c.address); else picked.video(c.address);
            }));
            if (!c.audio) firstVideo = false;
        }
        body.addView(section(a, "Vídeo", sub));
        body.addView(wrap(a, videos));
        if (audios.getChildCount() > 0) {
            body.addView(section(a, "Audio", sub));
            body.addView(wrap(a, audios));
        }
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(body);
        int width = a.getResources().getDisplayMetrics().widthPixels;
        body.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), 0);
        root.addView(sv, new LinearLayout.LayoutParams(-1, Math.min((int) (a.getResources().getDisplayMetrics().heightPixels * 0.65f), body.getMeasuredHeight())));
        d.setContentView(root);
        d.setCanceledOnTouchOutside(true);
        d.setOnCancelListener(x -> { if (!done[0]) { done[0] = true; picked.none(); } });
        d.show();
        if (w != null) w.setLayout(-1, -2);
    }

    private static View row(Activity a, Choice c, boolean best, String chipText, int card, int text, int sub, int accent, View.OnClickListener click) {
        if (chipText != null) best = true;
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(a, 64));
        row.setPadding(dp(a, 16), dp(a, 10), dp(a, 16), dp(a, 10));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(blend(card, text, 0.12f)), null, new ColorDrawable(Color.WHITE)));
        Glyph g = new Glyph(a, c.audio, text);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(dp(a, 26), dp(a, 26));
        glp.rightMargin = dp(a, 14);
        row.addView(g, glp);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = new LinearLayout(a);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(a);
        t.setText(c.title()); t.setTextColor(text); t.setTextSize(17);
        line.addView(t);
        if (best) {
            TextView chip = new TextView(a);
            chip.setText(chipText != null ? chipText : "Mejor calidad"); chip.setTextColor(Color.WHITE); chip.setTextSize(12);
            chip.setPadding(dp(a, 8), dp(a, 2), dp(a, 8), dp(a, 2));
            GradientDrawable cb = new GradientDrawable(); cb.setColor(accent); cb.setCornerRadius(dp(a, 10));
            chip.setBackground(cb);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = dp(a, 8);
            line.addView(chip, lp);
        }
        col.addView(line);
        String det = c.detail();
        if (!det.isEmpty()) {
            TextView dt = new TextView(a);
            dt.setText(det); dt.setTextColor(sub); dt.setTextSize(13);
            col.addView(dt);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        String size = bytes(c.size);
        if (!size.isEmpty()) {
            TextView s = new TextView(a);
            s.setText(size); s.setTextColor(sub); s.setTextSize(13);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = dp(a, 12);
            row.addView(s, lp);
        }
        row.setContentDescription(c.title() + ", " + det + ", " + size);
        row.setOnClickListener(click);
        return row;
    }

    private static LinearLayout card(Activity a, int color) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(a, 14));
        l.setBackground(g);
        l.setClipToOutline(true);
        return l;
    }

    private static View wrap(Activity a, View v) {
        FrameLayout f = new FrameLayout(a);
        f.setPadding(dp(a, 16), 0, dp(a, 16), 0);
        f.addView(v, new FrameLayout.LayoutParams(-1, -2));
        return f;
    }

    private static View section(Activity a, String s, int color) {
        TextView t = new TextView(a);
        t.setText(s); t.setTextColor(color); t.setTextSize(15);
        t.setPadding(dp(a, 32), dp(a, 16), dp(a, 32), dp(a, 8));
        return t;
    }

    /** Icono de reproducir (círculo con triángulo) o altavoz. */
    private static final class Glyph extends View {
        private final boolean audio; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(Context c, boolean audio, int color) { super(c); this.audio = audio; p.setColor(color); p.setStrokeWidth(c.getResources().getDisplayMetrics().density * 2f); }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(), s = Math.min(w, h);
            Path path = new Path();
            if (!audio) {
                p.setStyle(Paint.Style.STROKE);
                cv.drawCircle(w / 2, h / 2, s / 2 - p.getStrokeWidth(), p);
                p.setStyle(Paint.Style.FILL);
                path.moveTo(w * 0.40f, h * 0.30f); path.lineTo(w * 0.72f, h * 0.5f); path.lineTo(w * 0.40f, h * 0.70f); path.close();
                cv.drawPath(path, p);
            } else {
                p.setStyle(Paint.Style.FILL);
                path.moveTo(w * 0.12f, h * 0.38f); path.lineTo(w * 0.30f, h * 0.38f); path.lineTo(w * 0.52f, h * 0.18f);
                path.lineTo(w * 0.52f, h * 0.82f); path.lineTo(w * 0.30f, h * 0.62f); path.lineTo(w * 0.12f, h * 0.62f); path.close();
                cv.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                cv.drawArc(w * 0.45f, h * 0.32f, w * 0.75f, h * 0.68f, -50, 100, false, p);
                cv.drawArc(w * 0.45f, h * 0.18f, w * 0.92f, h * 0.82f, -50, 100, false, p);
            }
        }
    }

    // ---------- utilidades ----------

    private static String author(Object aweme) {
        Object a = call(aweme, "getAuthor");
        Object u = a == null ? null : call(a, "getUniqueId");
        String s = u == null ? "tiktok" : String.valueOf(u);
        return s.trim().isEmpty() ? "tiktok" : s.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static String bytes(long b) {
        if (b <= 0) return "";
        if (b >= 1048576) return String.format(Locale.US, "%.1f MB", b / 1048576.0);
        return (b / 1024) + " KB";
    }

    private static String key(Object urlModel) { Object k = call(urlModel, "getUrlKey"); return k == null ? null : String.valueOf(k); }

    private static String first(Object urlModel) {
        Object l = call(urlModel, "getUrlList");
        if (l instanceof List) for (Object o : (List<?>) l) if (o instanceof String && !((String) o).isEmpty()) return (String) o;
        return null;
    }

    private static Object call(Object o, String m) {
        if (o == null) return null;
        try { return XposedHelpers.callMethod(o, m); } catch (Throwable t) { return null; }
    }

    private static long num(Object o, String m) {
        Object v = call(o, m);
        return v instanceof Number ? ((Number) v).longValue() : 0;
    }

    private static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    private static int blend(int a, int b, float t) {
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }
}
