package dev.ryan.tikratu.mods.interaction;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Comentarios y fotos (Tigrik 2.0.0: grf9, faBg, baDG):
 * <ul>
 *   <li>Resultados de encuestas sin votar: PollCell.o7(PollInfo) = true.</li>
 *   <li>Sin sugerencias al escribir: ExposedEmojiPanelTrigger.Dt = false y
 *       TypingStickerRecommendAssem.Nt(false).</li>
 *   <li>@usuario en vez del nombre: BaseCommentCell.m8(CharSequence) recibe "@" + uniqueId.</li>
 *   <li>Fotos en la mejor calidad: en X.08F9 se elige la imagen de más píxeles (≤ 8 MP, ≤ 4096 px).</li>
 * </ul>
 */
public class CommentsPhotosBlocker {
    private static final String TAG = "(TikRatu | Comentarios): ";
    private static final long PHOTO_PIXELS = 8_000_000L;

    public void block(ClassLoader cl) {
        constBool(cl, "com.ss.android.ugc.aweme.commentv2.commentlist.powercell.PollCell", "o7", true, Prefs.KEY_POLL_RESULTS, "encuestas");
        constBool(cl, "com.ss.android.ugc.aweme.comment.keyboard.keyboardv2.refactor.ExposedEmojiPanelTrigger", "Dt", false, Prefs.KEY_HIDE_TYPING_SUGGEST, "emoji al escribir");
        try {
            Class<?> t = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.comment.keyboard.keyboardv2.refactor.TypingStickerRecommendAssem", cl);
            if (t != null) {
                XposedHelpers.findAndHookMethod(t, "Nt", boolean.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (RuntimeSettings.enabled(Prefs.KEY_HIDE_TYPING_SUGGEST, false)) param.args[0] = false;
                    }
                });
                ModuleLog.line(TAG + "hooked stickers al escribir");
            }
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo stickers al escribir (" + t.getMessage() + ")");
        }
        hookHandle(cl);
        hookPhotos(cl);
    }

    private void constBool(ClassLoader cl, String cls, String name, final boolean value, final String key, String what) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
            if (c == null) { ModuleLog.line(TAG + cls + " no cargada (" + what + ")"); return; }
            int n = 0;
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getReturnType() != boolean.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (RuntimeSettings.enabled(key, false)) param.setResult(value);
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked " + what + " (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo " + what + " (" + t.getMessage() + ")");
        }
    }

    private void hookHandle(ClassLoader cl) {
        try {
            Class<?> cell = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.commentv2.commentlist.powercell.BaseCommentCell", cl);
            final Class<?> comment = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.comment.model.Comment", cl);
            if (cell == null || comment == null) return;
            XposedHelpers.findAndHookMethod(cell, "m8", CharSequence.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!RuntimeSettings.enabled(Prefs.KEY_COMMENT_HANDLE, false)) return;
                    Object c = findField(param.thisObject, comment);
                    if (c == null) return;
                    try {
                        if (XposedHelpers.callMethod(c, "getCommerceInfo") != null) return;
                    } catch (Throwable ignored) {
                    }
                    try {
                        Object user = XposedHelpers.callMethod(c, "getUser");
                        Object id = user == null ? null : XposedHelpers.callMethod(user, "getUniqueId");
                        if (id instanceof String && !((String) id).trim().isEmpty()) {
                            String s = ((String) id).trim();
                            param.args[0] = "@" + (s.startsWith("@") ? s.substring(1) : s);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
            ModuleLog.line(TAG + "hooked @usuario en comentarios");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo @usuario (" + t.getMessage() + ")");
        }
    }

    private static Object findField(Object o, Class<?> type) {
        for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (!type.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(o);
                    if (v != null) return v;
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private void hookPhotos(ClassLoader cl) {
        try {
            Class<?> host = XposedHelpers.findClassIfExists("X.08F9", cl);
            final Class<?> info = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.feed.model.PhotoModeImageInfo", cl);
            if (host == null || info == null) { ModuleLog.line(TAG + "fotos: X.08F9 no encontrada"); return; }
            int n = 0;
            for (Method m : host.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length < 1 || p[0] != info) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (RuntimeSettings.enabled(Prefs.KEY_PHOTO_BEST, false)) best(param.args[0]);
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked fotos en máxima calidad (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo fotos (" + t.getMessage() + ")");
        }
    }

    private static long pixels(Object url) {
        if (url == null) return 0;
        try {
            long w = ((Number) XposedHelpers.callMethod(url, "getWidth")).longValue();
            long h = ((Number) XposedHelpers.callMethod(url, "getHeight")).longValue();
            return Math.max(w, h) > 4096 ? Long.MAX_VALUE : w * h;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void best(Object info) {
        if (info == null) return;
        try {
            Object list = XposedHelpers.getObjectField(info, "imageList");
            if (!(list instanceof List)) return;
            for (Object img : (List<?>) list) {
                if (img == null) continue;
                Object cur = XposedHelpers.getObjectField(img, "displayImageNoWatermark");
                long px = pixels(cur);
                Object rates = XposedHelpers.getObjectField(img, "bitrateImages");
                if (!(rates instanceof List)) continue;
                Object pick = cur;
                for (Object r : (List<?>) rates) {
                    Object u = r == null ? null : XposedHelpers.getObjectField(r, "image");
                    long p = pixels(u);
                    if (p > px && p <= PHOTO_PIXELS) { pick = u; px = p; }
                }
                if (pick != cur) {
                    XposedHelpers.setObjectField(img, "displayImageNoWatermark", pick);
                    if (XposedHelpers.getObjectField(img, "targetMultiRateImageUrl") != null)
                        XposedHelpers.setObjectField(img, "targetMultiRateImageUrl", pick);
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
