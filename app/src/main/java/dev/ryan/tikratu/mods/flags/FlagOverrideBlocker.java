package dev.ryan.tikratu.mods.flags;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Motor de experimentos: cambia por nombre los ajustes/experimentos que TikTok lee de su
 * lector de configuración (bv4.m: LIZJ(int, String, boolean, boolean), LJIIJJI(int, int,
 * String, boolean)...). Se deja pasar la lectura y, si el nombre está en la tabla efectiva,
 * se devuelve el valor de TikRatu convertido al tipo que espera TikTok.
 *
 * <p>La tabla efectiva se recalcula solo cuando cambian los ajustes de TikRatu
 * (RuntimeSettings.generation), así que cada lectura cuesta una consulta a un HashMap.
 */
public class FlagOverrideBlocker {
    private static final String TAG = "(TikRatu | Flags): ";
    private static final String READER = "bv4.m";

    private static volatile Map<String, Object> effective = new HashMap<>();
    private static volatile int builtFor = -1;
    private static volatile int applied;

    public void block(ClassLoader classLoader) {
        if (!RuntimeSettings.enabled(Prefs.KEY_FLAGS_ENGINE, true)) return;
        Class<?> reader = XposedHelpers.findClassIfExists(READER, classLoader);
        if (reader == null) {
            ModuleLog.line(TAG + READER + " no existe en esta versión de TikTok");
            return;
        }
        int hooked = 0;
        for (Method m : reader.getDeclaredMethods()) {
            if (Modifier.isAbstract(m.getModifiers())) continue;
            Class<?> ret = m.getReturnType();
            if (!(ret == boolean.class || ret == int.class || ret == long.class || ret == float.class
                    || ret == double.class || ret == String.class)) continue;
            int keyIdx = -1;
            Class<?>[] p = m.getParameterTypes();
            for (int i = 0; i < p.length; i++) {
                if (p[i] == String.class) { keyIdx = i; break; }
            }
            if (keyIdx < 0) continue;
            final int idx = keyIdx;
            try {
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object k = param.args[idx];
                        if (!(k instanceof String)) return;
                        Object v = table().get(k);
                        if (v == null) return;
                        Object out = convert(v, ret);
                        if (out != null) {
                            param.setResult(out);
                            applied++;
                        }
                    }
                });
                hooked++;
            } catch (Throwable t) {
                ModuleLog.line(TAG + "fallo al enganchar " + m.getName() + " (" + t.getMessage() + ")");
            }
        }
        ModuleLog.line(TAG + "hooked " + READER + " (" + hooked + " lectores, "
                + FlagTable.DEFAULTS.size() + " fijos + " + FlagTable.GROUPS.size() + " por opción)");
    }

    private static Map<String, Object> table() {
        int gen = RuntimeSettings.generation();
        if (gen != builtFor) {
            synchronized (FlagOverrideBlocker.class) {
                if (gen != builtFor) {
                    effective = build();
                    builtFor = gen;
                }
            }
        }
        return effective;
    }

    /** Orden de prioridad igual que el mod: opciones propias > fijos > grupos. */
    private static Map<String, Object> build() {
        Map<String, Object> m = new HashMap<>(256);
        for (Map.Entry<String, Object[]> e : FlagTable.GROUPS.entrySet()) {
            if (groupOn((Integer) e.getValue()[0])) m.put(e.getKey(), e.getValue()[1]);
        }
        if (RuntimeSettings.enabled(Prefs.KEY_FLAGS_DEFAULTS, true)) m.putAll(FlagTable.DEFAULTS);
        own(m);
        return m;
    }

    private static boolean groupOn(int g) {
        switch (g) {
            case 0: return RuntimeSettings.enabled(Prefs.KEY_AD_BLOCKER, true);
            case 1: return RuntimeSettings.enabled(Prefs.KEY_DM_STICKER_SUGGEST_OFF, false);
            case 2: return RuntimeSettings.enabled(Prefs.KEY_HIDE_TAKO_AI, false);
            case 4: return RuntimeSettings.enabled(Prefs.KEY_UPLOAD_ORIGINAL, false);
            default: return false;
        }
    }

    /** Experimentos ligados a opciones concretas (own() del mod). */
    private static void own(Map<String, Object> m) {
        if (on(Prefs.KEY_HIDE_SEARCH_SUGGEST)) {
            m.put("show_suggest_search_words", 0);
            m.put("search_lynx_recommend_first_screen", 0);
        }
        if (on(Prefs.KEY_REDUCE_STUTTER)) m.put("feed_jato_queue_buffer_opt", 1);
        if (on(Prefs.KEY_COMMENTS_NO_SHRINK)) m.put("video_shrink_by_comment", 0);
        if (on(Prefs.KEY_COMMENTS_NO_LONGPRESS_EMOJI)) m.put("long_press_quick_comment", 0);
        if (on(Prefs.KEY_FAV_NO_LONGPRESS)) m.put("enable_favorite_long_click", 0);
        if (on(Prefs.KEY_COMMENTS_EXPAND)) m.put("comment_panel_full_page", 1);
        if (on(Prefs.KEY_COMMENTS_DANMAKU)) {
            m.put("danmaku_exp", 1);
            m.put("landscape_support_danmaku", 1);
        }
        if (on(Prefs.KEY_COMMENTS_NEW_EMOJI)) {
            m.put("tt_cmt_new_emoji", 2);
            m.put("tt_im_new_emoji", 2);
            m.put("tt_repost_new_emoji", 3);
        }
    }

    private static boolean on(String key) {
        return RuntimeSettings.enabled(key, false);
    }

    private static Object convert(Object v, Class<?> ret) {
        if (ret == boolean.class) {
            if (v instanceof Boolean) return v;
            if (v instanceof Number) return ((Number) v).intValue() != 0;
        } else if (ret == int.class) {
            if (v instanceof Number) return ((Number) v).intValue();
            if (v instanceof Boolean) return ((Boolean) v) ? 1 : 0;
        } else if (ret == long.class) {
            if (v instanceof Number) return ((Number) v).longValue();
            if (v instanceof Boolean) return ((Boolean) v) ? 1L : 0L;
        } else if (ret == float.class) {
            if (v instanceof Number) return ((Number) v).floatValue();
        } else if (ret == double.class) {
            if (v instanceof Number) return ((Number) v).doubleValue();
        } else if (ret == String.class) {
            return String.valueOf(v);
        }
        return null;
    }

    public static int applied() {
        return applied;
    }
}
