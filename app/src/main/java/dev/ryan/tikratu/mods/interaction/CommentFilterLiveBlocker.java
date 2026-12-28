package dev.ryan.tikratu.mods.interaction;

import android.content.Context;
import android.content.SharedPreferences;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * <ul>
 *   <li>Filtro de comentarios (grf9.onCommentPage, nativo en Tigrik): en X.0vJy, cada página
 *       CommentItemList pierde los comentarios con palabras o de cuentas bloqueadas.</li>
 *   <li>Recordar calidad de LIVE (gmJV.pick/notePick, nativos): PullStreamService.gF0(String)
 *       guarda la calidad elegida y uQ2(String, ...) la devuelve en las siguientes salas.</li>
 * </ul>
 */
public class CommentFilterLiveBlocker {
    private static final String TAG = "(TikRatu | FiltroCom): ";

    public void block(ClassLoader cl) {
        hookComments(cl);
        hookLiveQuality(cl);
    }

    private static String[] list(String key) {
        String raw = RuntimeSettings.getString(key, "");
        List<String> out = new ArrayList<>();
        for (String w : raw.split(",")) {
            String s = w.trim().toLowerCase(Locale.ROOT);
            if (s.startsWith("@")) s = s.substring(1);
            if (!s.isEmpty()) out.add(s);
        }
        return out.toArray(new String[0]);
    }

    private void hookComments(ClassLoader cl) {
        try {
            final Class<?> page = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.comment.model.CommentItemList", cl);
            if (page == null) {
                ModuleLog.line(TAG + "CommentItemList no encontrada");
                return;
            }
            int n = 0;
            // X.0vNg en musically 48.3.3, X.0vJy en trill: se prueban ambos.
            for (String hn : new String[]{"X.0vNg", "X.0vJy"}) {
            Class<?> host = XposedHelpers.findClassIfExists(hn, cl);
            if (host == null) continue;
            for (Method m : host.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length < 2 || p[0] != page) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        String[] words = list(Prefs.KEY_COMMENT_BLOCK_WORDS), users = list(Prefs.KEY_COMMENT_BLOCK_USERS);
                        if (words.length == 0 && users.length == 0) return;
                        filter(param.args[0], words, users);
                    }
                });
                n++;
            }
            }
            ModuleLog.line(TAG + "hooked páginas de comentarios (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo comentarios (" + t.getMessage() + ")");
        }
    }

    @SuppressWarnings("unchecked")
    private static void filter(Object page, String[] words, String[] users) {
        if (page == null) return;
        for (Field f : page.getClass().getDeclaredFields()) {
            if (!List.class.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(page);
                if (!(v instanceof List) || ((List<?>) v).isEmpty()) continue;
                List<Object> keep = new ArrayList<>();
                int dropped = 0;
                for (Object c : (List<Object>) v) {
                    if (c != null && blocked(c, words, users)) { dropped++; continue; }
                    keep.add(c);
                }
                if (dropped > 0) {
                    try { ((List<Object>) v).retainAll(keep); } catch (UnsupportedOperationException e) { f.set(page, keep); }
                    ModuleLog.line(TAG + dropped + " comentario(s) ocultados");
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean blocked(Object c, String[] words, String[] users) {
        try {
            if (words.length > 0) {
                Object t = XposedHelpers.callMethod(c, "getText");
                if (t instanceof String) {
                    String s = ((String) t).toLowerCase(Locale.ROOT);
                    for (String w : words) if (s.contains(w)) return true;
                }
            }
            if (users.length > 0) {
                Object u = XposedHelpers.callMethod(c, "getUser");
                Object id = u == null ? null : XposedHelpers.callMethod(u, "getUniqueId");
                if (id instanceof String) {
                    String s = ((String) id).toLowerCase(Locale.ROOT);
                    for (String w : users) if (s.equals(w)) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    // ---------- calidad de LIVE ----------

    private static SharedPreferences prefs() {
        Context ctx = RuntimeSettings.context();
        return ctx == null ? null : ctx.getSharedPreferences("tikratu_live", Context.MODE_PRIVATE);
    }

    private void hookLiveQuality(ClassLoader cl) {
        try {
            Class<?> s = XposedHelpers.findClassIfExists("com.bytedance.android.live.livepullstream.PullStreamService", cl);
            if (s == null) { ModuleLog.line(TAG + "PullStreamService no cargada"); return; }
            int n = 0;
            for (Method m : s.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (m.getName().equals("gF0") && p.length == 1 && p[0] == String.class) {
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (!RuntimeSettings.enabled(Prefs.KEY_LIVE_KEEP_QUALITY, false)) return;
                            SharedPreferences sp = prefs();
                            if (sp != null && param.args[0] instanceof String) sp.edit().putString("q", (String) param.args[0]).apply();
                        }
                    });
                    n++;
                } else if (m.getName().equals("uQ2") && m.getReturnType() == String.class && p.length >= 1 && p[0] == String.class) {
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (!RuntimeSettings.enabled(Prefs.KEY_LIVE_KEEP_QUALITY, false)) return;
                            SharedPreferences sp = prefs();
                            String q = sp == null ? null : sp.getString("q", null);
                            if (q != null && !q.isEmpty()) param.setResult(q);
                        }
                    });
                    n++;
                }
            }
            ModuleLog.line(TAG + "hooked calidad de LIVE (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo LIVE (" + t.getMessage() + ")");
        }
    }
}
