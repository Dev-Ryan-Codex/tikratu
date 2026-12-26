package dev.ryan.tikratu.mods.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Botón "traducir" junto a la X del panel de comentarios.
 *
 * <p>El panel (ids title_panel_*) se monta por código, así que se busca en cada ventana
 * (actividad o diálogo) con un listener de layout con debounce. Al pulsar el botón los
 * comentarios visibles, y los que aparecen al desplazarse, se traducen al idioma de la app;
 * al volver a pulsarlo se restauran los textos originales.
 *
 * <p>Traducción: endpoint público de Google Translate (client=gtx), solo con el texto del
 * comentario y solo cuando el usuario activa el botón.
 */
public class CommentTranslateBlocker {
    private static final String TAG = "(TikRatu | CommentTranslate): ";
    private static final int TAG_ATTACHED = 0x7e0b0001;
    private static final int TAG_BUTTON = 0x7e0b0002;
    private static final int TAG_ORIG = 0x7e0b0003;
    private static final int TAG_TR = 0x7e0b0004;
    private static final int ACTIVE_COLOR = 0xFF25F4EE;

    private static int idTitle, idRoot, idList, idCommentContent;
    private static volatile boolean active;
    private static boolean diagDone = true, toastShown;

    private static final Map<String, String> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<String, String>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, String> e) {
                    return size() > 600;
                }
            });
    private static final Set<String> PENDING = Collections.synchronizedSet(new HashSet<>());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);

    public void block(ClassLoader classLoader) {
        if (!RuntimeSettings.enabled(Prefs.KEY_COMMENT_TRANSLATE, true)) return;
        try {
            XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Activity a = (Activity) param.thisObject;
                    if (a.getWindow() != null) attach(a.getWindow().getDecorView());
                    startWindowPoll();
                }
            });
            XposedHelpers.findAndHookMethod(Dialog.class, "show", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Dialog d = (Dialog) param.thisObject;
                    if (d.getWindow() != null) attach(d.getWindow().getDecorView());
                }
            });
            // Cualquier otra ventana (paneles propios de TikTok añadidos con WindowManager).
            dev.ryan.tikratu.compat.XposedBridge.hookAllMethods(
                    Class.forName("android.view.WindowManagerGlobal"), "addView", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args.length > 0 && param.args[0] instanceof View) attach((View) param.args[0]);
                }
            });
            ModuleLog.line(TAG + "hooked ventanas (Activity.onResume / Dialog.show)");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo al instalar (" + t + ")");
        }
    }

    private static boolean polling;

    /** Revisa cada 1,5 s todas las ventanas del proceso (WindowManagerGlobal.mViews). */
    private static void startWindowPoll() {
        if (polling) return;
        polling = true;
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        h.post(new Runnable() {
            @Override
            public void run() {
                try {
                    Class<?> wmg = Class.forName("android.view.WindowManagerGlobal");
                    Object inst = wmg.getMethod("getInstance").invoke(null);
                    java.lang.reflect.Field f = wmg.getDeclaredField("mViews");
                    f.setAccessible(true);
                    Object views = f.get(inst);
                    if (views instanceof List) {
                        for (Object v : new ArrayList<>((List<?>) views)) {
                            if (v instanceof View) attach((View) v);
                        }
                    }
                } catch (Throwable t) {
                    ModuleLog.line(TAG + "poll ventanas: " + t);
                    return;
                }
                h.postDelayed(this, 1500);
            }
        });
    }

    private static void attach(final View decor) {
        if (decor == null || decor.getTag(TAG_ATTACHED) != null) return;
        decor.setTag(TAG_ATTACHED, Boolean.TRUE);
        if (idTitle == 0) {
            Resources r = decor.getResources();
            String pkg = decor.getContext().getPackageName();
            idTitle = r.getIdentifier("title_panel_comment_title_container", "id", pkg);
            idRoot = r.getIdentifier("title_panel_root", "id", pkg);
            idList = r.getIdentifier("title_panel_list", "id", pkg);
            idCommentContent = r.getIdentifier("tv_comment_content", "id", pkg);
        }
        ModuleLog.line(TAG + "ventana " + decor.getClass().getName() + " idTitle=" + idTitle);
        if (idTitle == 0) return;
        // Throttle (no debounce): con un vídeo en reproducción hay layouts continuos y un
        // debounce no llegaría a ejecutarse nunca.
        final boolean[] pending = {false};
        final Runnable scan = () -> {
            pending[0] = false;
            try {
                scan(decor);
            } catch (Throwable t) {
                ModuleLog.line(TAG + "error (" + t + ")");
            }
        };
        decor.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            if (pending[0]) return;
            pending[0] = true;
            decor.postDelayed(scan, 300);
        });
    }

    private static int diagFinds = 99;

    private static int scanLogs = 99, lastCount;

    private static void scan(View decor) {
        View title = decor.findViewById(idTitle);
        if (title == null || !title.isShown()) title = findTitleByText(decor);
        boolean logNow = false;
        List<View> all = null;
        if (scanLogs < 14) {
            all = new ArrayList<>();
            collect(decor, all, 0);
            if (Math.abs(all.size() - lastCount) >= 120) { lastCount = all.size(); scanLogs++; logNow = true; }
        }
        if (logNow) {
            Map<String, Integer> hist = new java.util.HashMap<>();
            int tvs = 0;
            StringBuilder coment = new StringBuilder();
            for (View v : all) {
                String c = v.getClass().getName();
                hist.merge(c.substring(c.lastIndexOf('.') + 1), 1, Integer::sum);
                if (v instanceof TextView) {
                    tvs++;
                    String t = ((TextView) v).getText().toString();
                    if (t.toLowerCase(Locale.ROOT).contains("coment") && coment.length() < 300)
                        coment.append(" '").append(trim(t)).append("'#").append(entryName(v));
                }
            }
            List<Map.Entry<String, Integer>> top = new ArrayList<>(hist.entrySet());
            top.sort((a, b) -> b.getValue() - a.getValue());
            ModuleLog.line(TAG + "scan " + decor.getClass().getSimpleName() + " vistas=" + all.size()
                    + " textos=" + tvs + " título=" + (title != null) + " top=" + top.subList(0, Math.min(8, top.size()))
                    + " coment:" + coment);
        }
        if (diagFinds < 3 && (title == null || !title.isShown())) diagFind(decor);
        if (title == null || !title.isShown()) return;
        ViewGroup root = panelRoot(title);
        if (root == null) return;
        if (!diagDone) {
            diagDone = true;
            dump(root);
        }
        int[] tl = new int[2];
        title.getLocationOnScreen(tl);
        titleBottom = tl[1] + title.getHeight();
        View close = lastClose != null ? lastClose.get() : null;
        if (close == null || !close.isShown() || close.getRootView() != decor) {
            close = findClose(root);
            lastClose = close != null ? new java.lang.ref.WeakReference<>(close) : null;
        }
        if (close != null) placeButton(root, close);
        if (active) translateVisible(root);
    }

    /** Primer ancestro del título que ocupa casi todo el ancho y al menos el 40 % del alto. */
    private static ViewGroup panelRoot(View title) {
        View decor = title.getRootView();
        int dh = decor.getHeight(), dw = decor.getWidth();
        View v = title;
        for (int i = 0; i < 25 && v != null; i++) {
            ViewParent p = v.getParent();
            if (!(p instanceof ViewGroup)) break;
            v = (View) p;
            if (v.getWidth() >= dw * 0.9 && v.getHeight() >= dh * 0.4) return (ViewGroup) v;
        }
        return null;
    }

    // ---------- botón ----------

    /** La X: vista clicable pequeña arriba a la derecha del panel. */
    private static View findClose(ViewGroup root) {
        int[] rl = new int[2];
        root.getLocationOnScreen(rl);
        View decor = root.getRootView();
        float dp = root.getResources().getDisplayMetrics().density;
        int screenRight = decor.getWidth();
        List<View> all = new ArrayList<>();
        collect(decor, all, 0);
        View best = null;
        int bestScore = Integer.MIN_VALUE;
        for (View v : all) {
            if (v.getTag(TAG_BUTTON) != null || !v.isShown() || !v.isClickable()) continue;
            int w = v.getWidth(), h = v.getHeight();
            if (w < 20 * dp || h < 20 * dp || w > 72 * dp || h > 72 * dp) continue;
            int[] l = new int[2];
            v.getLocationOnScreen(l);
            if (l[1] < rl[1] - 20 * dp || l[1] > titleBottom) continue;
            if (screenRight - (l[0] + w) > 40 * dp) continue;
            int score = l[0];
            CharSequence d = v.getContentDescription();
            if (d != null && d.length() > 0) score += 10000;
            if (score > bestScore) {
                bestScore = score;
                best = v;
            }
        }
        return best;
    }

    private static void placeButton(ViewGroup root, View close) {
        FrameLayout frame = frameAncestor(close, root);
        if (frame == null) return;
        TextView btn = (TextView) frame.getTag(TAG_BUTTON);
        if (btn == null || btn.getParent() != frame) {
            btn = makeButton(frame, close);
            frame.setTag(TAG_BUTTON, btn);
        }
        int size = Math.max(close.getWidth(), close.getHeight());
        float dp = frame.getResources().getDisplayMetrics().density;
        int gap = (int) (10 * dp);
        int[] fl = new int[2], cl = new int[2];
        frame.getLocationOnScreen(fl);
        close.getLocationOnScreen(cl);
        int left = cl[0] - fl[0] - size - gap;
        int top = cl[1] - fl[1] + (close.getHeight() - size) / 2;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) btn.getLayoutParams();
        if (lp.width != size || lp.leftMargin != left || lp.topMargin != top) {
            lp.width = size;
            lp.height = size;
            lp.leftMargin = left;
            lp.topMargin = top;
            btn.setLayoutParams(lp);
        }
        style(btn);
        makeRoom(root, left + fl[0], cl[1], cl[1] + close.getHeight(), gap);
    }

    /** Acorta la fila de la cabecera (p. ej. "Buscar: …") que llegaría debajo del botón. */
    private static void makeRoom(ViewGroup root, int btnLeft, int top, int bottom, int gap) {
        List<View> all = new ArrayList<>();
        collect(root, all, 0);
        View widest = null;
        for (View v : all) {
            if (v.getTag(TAG_BUTTON) != null || !v.isShown() || !(v instanceof ViewGroup)) continue;
            int[] l = new int[2];
            v.getLocationOnScreen(l);
            int r = l[0] + v.getWidth();
            if (l[1] + v.getHeight() <= top || l[1] >= bottom) continue;
            if (r <= btnLeft || l[0] >= btnLeft || v.getWidth() < 300) continue;
            if (v.getHeight() > (bottom - top) * 2) continue;
            if (widest == null || v.getWidth() > widest.getWidth()) widest = v;
        }
        if (widest == null || widest.getTag(TAG_ORIG) != null) return;
        int[] l = new int[2];
        widest.getLocationOnScreen(l);
        int extra = l[0] + widest.getWidth() - btnLeft + gap;
        widest.setTag(TAG_ORIG, Boolean.TRUE);
        widest.setPadding(widest.getPaddingLeft(), widest.getPaddingTop(),
                widest.getPaddingRight() + extra, widest.getPaddingBottom());
    }

    private static FrameLayout frameAncestor(View close, ViewGroup root) {
        View v = close;
        while (v != null) {
            ViewParent p = v.getParent();
            if (!(p instanceof View)) break;
            v = (View) p;
            if (v instanceof FrameLayout) return (FrameLayout) v;
            if (v == root) break;
        }
        ViewParent p = root.getParent();
        return root instanceof FrameLayout ? (FrameLayout) root
                : p instanceof FrameLayout ? (FrameLayout) p : null;
    }

    private static TextView makeButton(FrameLayout frame, View close) {
        TextView b = new TextView(frame.getContext());
        b.setTag(TAG_BUTTON, Boolean.TRUE);
        b.setText("文A");
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setContentDescription("Traducir comentarios");
        Drawable bg = null;
        Drawable cb = close.getBackground();
        if (cb != null && cb.getConstantState() != null) bg = cb.getConstantState().newDrawable().mutate();
        if (bg == null) {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(0x33FFFFFF);
            bg = g;
        }
        b.setBackground(bg);
        b.setClickable(true);
        b.setOnClickListener(v -> toggle((TextView) v));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(close.getWidth(), close.getHeight());
        lp.gravity = Gravity.TOP | Gravity.START;
        frame.addView(b, lp);
        ModuleLog.line(TAG + "botón añadido junto a " + close.getClass().getName()
                + " desc=" + close.getContentDescription());
        return b;
    }

    private static void style(TextView b) {
        b.setTextColor(active ? ACTIVE_COLOR : Color.WHITE);
    }

    private static void toggle(TextView btn) {
        active = !active;
        style(btn);
        ViewGroup root = panelRoot(btn);
        View decor = btn.getRootView();
        View title = decor.findViewById(idTitle);
        if (title == null || !title.isShown()) title = findTitleByText(decor);
        if (title != null) root = panelRoot(title);
        if (root == null) return;
        if (active) {
            if (!toastShown) {
                toastShown = true;
                Toast.makeText(btn.getContext(), "Traduciendo comentarios al "
                        + targetLocale(btn).getDisplayLanguage(targetLocale(btn)), Toast.LENGTH_SHORT).show();
            }
            translateVisible(root);
        } else {
            restore(root);
        }
    }

    // ---------- traducción ----------

    private static Locale targetLocale(View v) {
        Locale l = v.getResources().getConfiguration().getLocales().get(0);
        return l != null ? l : Locale.getDefault();
    }

    private static String targetLang(View v) {
        Locale l = targetLocale(v);
        String lang = l.getLanguage();
        if ("zh".equals(lang)) return "TW".equals(l.getCountry()) || "HK".equals(l.getCountry()) ? "zh-TW" : "zh-CN";
        if ("in".equals(lang)) return "id";
        if ("iw".equals(lang)) return "he";
        return lang;
    }

    private static List<TextView> commentTexts(ViewGroup root) {
        ViewGroup scope = root;
        List<View> all = new ArrayList<>();
        collect(scope, all, 0);
        List<TextView> out = new ArrayList<>();
        for (View v : all) {
            if (!(v instanceof TextView) || !v.isShown() || v.getTag(TAG_BUTTON) != null) continue;
            if (isCommentText((TextView) v)) out.add((TextView) v);
        }
        return out;
    }

    private static boolean isCommentText(TextView tv) {
        CharSequence t = tv.getText();
        if (t == null || t.toString().trim().length() < 1) return false;
        if (tv instanceof android.widget.EditText) return false;
        int[] l = new int[2];
        tv.getLocationOnScreen(l);
        if (l[1] < titleBottom) return false;
        // TikTok 48.3: el cuerpo del comentario es blanco opaco y más grande (15 sp) que
        // el usuario, la fecha, "Responder" o los contadores (semitransparentes, 13 sp).
        float sp = tv.getTextSize() / tv.getResources().getDisplayMetrics().scaledDensity;
        if ((tv.getCurrentTextColor() >>> 24) == 0xFF && sp >= 14.5f) return true;
        if (idCommentContent != 0 && tv.getId() == idCommentContent) return true;
        String entry = entryName(tv);
        if (entry != null && (entry.contains("comment_content") || entry.equals("content")
                || entry.contains("comment_text") || entry.equals("tv_content"))) return true;
        return tv.getClass().getName().toLowerCase(Locale.ROOT).contains("mention");
    }

    private static void translateVisible(ViewGroup root) {
        final String tl = targetLang(root);
        for (final TextView tv : commentTexts(root)) {
            final String cur = tv.getText().toString();
            Object done = tv.getTag(TAG_TR);
            if (done != null && cur.equals(done)) continue;
            tv.setTag(TAG_ORIG, tv.getText());
            tv.setTag(TAG_TR, null);
            final String key = tl + "|" + cur;
            String cached = CACHE.get(key);
            if (cached != null) {
                apply(tv, cur, cached);
                continue;
            }
            if (!PENDING.add(key)) continue;
            POOL.execute(() -> {
                String res = null;
                try {
                    res = translate(cur, tl);
                } catch (Throwable t) {
                    ModuleLog.line(TAG + "fallo de traducción (" + t.getClass().getSimpleName() + ")");
                } finally {
                    PENDING.remove(key);
                }
                // Mismo idioma: se guarda el original para no volver a pedirlo.
                final String out = res != null ? res : cur;
                CACHE.put(key, out);
                tv.post(() -> {
                    if (active && tv.getText().toString().equals(cur)) apply(tv, cur, out);
                });
            });
        }
    }

    private static void apply(TextView tv, String original, String translated) {
        if (translated.equals(original)) {
            tv.setTag(TAG_TR, original);
            return;
        }
        tv.setText(translated);
        tv.setTag(TAG_TR, translated);
    }

    private static void restore(ViewGroup root) {
        for (TextView tv : commentTexts(root)) {
            Object tr = tv.getTag(TAG_TR), orig = tv.getTag(TAG_ORIG);
            if (tr != null && orig instanceof CharSequence && tv.getText().toString().equals(tr)) {
                tv.setText((CharSequence) orig);
            }
            tv.setTag(TAG_TR, null);
        }
    }

    /** Devuelve la traducción, o null si el texto ya está en el idioma de destino. */
    private static String translate(String text, String tl) throws Exception {
        String url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl="
                + URLEncoder.encode(tl, "UTF-8") + "&dt=t&q=" + URLEncoder.encode(text, "UTF-8");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(8000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            JSONArray rootArr = new JSONArray(bo.toString("UTF-8"));
            String src = rootArr.optString(2, "");
            if (src.equalsIgnoreCase(tl) || (src.length() >= 2 && tl.startsWith(src))) return null;
            JSONArray segs = rootArr.getJSONArray(0);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < segs.length(); i++) {
                JSONArray s = segs.optJSONArray(i);
                if (s != null && !s.isNull(0)) sb.append(s.optString(0));
            }
            return sb.length() > 0 ? sb.toString() : null;
        } finally {
            c.disconnect();
        }
    }

    // ---------- utilidades ----------

    private static void collect(View v, List<View> out, int depth) {
        out.add(v);
        if (depth > 400 || !(v instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out, depth + 1);
    }

    private static String entryName(View v) {
        if (v.getId() == View.NO_ID || (v.getId() >>> 24) != 0x7f) return null;
        try {
            return v.getResources().getResourceEntryName(v.getId());
        } catch (Throwable t) {
            return null;
        }
    }

    static String clean(CharSequence c) {
        return c == null ? "" : c.toString().replaceAll("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\u00A0]", " ").trim();
    }

    /** Título "N comentarios" (los ids de recursos están ofuscados; se busca por texto). */
    private static java.lang.ref.WeakReference<View> lastTitle;
    private static long lastSearch;
    private static java.lang.ref.WeakReference<View> lastClose;
    private static int titleBottom;

    private static View findTitleByText(View decor) {
        View cached = lastTitle != null ? lastTitle.get() : null;
        if (cached != null && cached.isAttachedToWindow() && cached.getRootView() == decor) {
            return cached.isShown() ? cached : null;
        }
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastSearch < 1000) return null;
        lastSearch = now;
        View found = searchTitle(decor);
        if (found != null) lastTitle = new java.lang.ref.WeakReference<>(found);
        return found;
    }

    private static View searchTitle(View decor) {
        List<View> all = new ArrayList<>();
        collect(decor, all, 0);
        for (View v : all) {
            if (!(v instanceof TextView) || !v.isShown()) continue;
            String t = clean(((TextView) v).getText()).toLowerCase(Locale.ROOT);
            if (t.length() > 30 || t.isEmpty() || !Character.isDigit(t.charAt(0))) continue;
            if (t.contains("coment") || t.contains("comment")) return v;
        }
        return null;
    }

    /** Diagnóstico: busca el texto "N comentarios" y registra sus ancestros. */
    private static void diagFind(View decor) {
        List<View> all = new ArrayList<>();
        collect(decor, all, 0);
        for (View v : all) {
            if (!(v instanceof TextView) || !v.isShown()) continue;
            String t = clean(((TextView) v).getText()).toLowerCase(Locale.ROOT);
            if (t.isEmpty()) continue;
            if (!t.contains("comentario") || t.length() > 30 || !Character.isDigit(t.charAt(0))) continue;
            diagFinds++;
            StringBuilder sb = new StringBuilder("título '" + t + "' en ventana " + decor.getClass().getName() + ": ");
            View a = v;
            for (int i = 0; i < 14 && a != null; i++) {
                String c = a.getClass().getName();
                sb.append(c.substring(c.lastIndexOf('.') + 1));
                String e = entryName(a);
                if (e != null) sb.append('#').append(e);
                sb.append(" < ");
                ViewParent p = a.getParent();
                a = p instanceof View ? (View) p : null;
            }
            ModuleLog.line(TAG + sb);
            ViewParent p = v.getParent();
            for (int i = 0; i < 4 && p instanceof View; i++) p = ((View) p).getParent();
            if (p instanceof ViewGroup && !diagDone) {
                diagDone = true;
                dump((ViewGroup) p);
            }
            return;
        }
    }

    /** Diagnóstico: estructura del panel (una vez por proceso). */
    private static void dump(ViewGroup root) {
        List<String> lines = new ArrayList<>();
        dumpRec(root, 0, lines);
        ModuleLog.line(TAG + "panel " + root.getClass().getName() + " (" + lines.size() + " vistas)");
        for (String l : lines) ModuleLog.line(TAG + "| " + l);
    }

    private static void dumpRec(View v, int depth, List<String> out) {
        if (out.size() >= 400 || !v.isShown()) return;
        int[] l = new int[2];
        v.getLocationOnScreen(l);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < depth; i++) sb.append(' ');
        String cls = v.getClass().getName();
        sb.append(cls.substring(cls.lastIndexOf('.') + 1));
        String e = entryName(v);
        if (e != null) sb.append(" #").append(e);
        if (v.isClickable()) sb.append(" C");
        CharSequence d = v.getContentDescription();
        if (d != null && d.length() > 0) sb.append(" d='").append(trim(d)).append('\'');
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            sb.append(" t='").append(trim(tv.getText())).append('\'')
              .append(String.format(" c=%08X s=%.0f", tv.getCurrentTextColor(), tv.getTextSize()));
        }
        sb.append(" [").append(l[0]).append(',').append(l[1]).append(' ')
                .append(v.getWidth()).append('x').append(v.getHeight()).append(']');
        out.add(sb.toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dumpRec(g.getChildAt(i), depth + 1, out);
        }
    }

    private static String trim(CharSequence c) {
        String s = c == null ? "" : c.toString().replace('\n', ' ');
        return s.length() > 28 ? s.substring(0, 28) + "…" : s;
    }
}
