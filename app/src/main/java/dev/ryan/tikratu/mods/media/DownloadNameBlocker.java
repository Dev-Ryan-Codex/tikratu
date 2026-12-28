package dev.ryan.tikratu.mods.media;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Nombres de las descargas (Tigrik cgmP.fileName/mended): en DefaultDownloadAbilityProtocol.LIZJ
 * (url, nombre, ...) el nombre "null..." se cambia por el ID del vídeo y, si se elige,
 * todos pasan a "@autor_ID" conservando la extensión.
 */
public class DownloadNameBlocker {
    private static final String TAG = "(TikRatu | NombreDescarga): ";
    private static Class<?> awemeClass;

    public void block(ClassLoader cl) {
        try {
            awemeClass = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.feed.model.Aweme", cl);
            Class<?> p = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.share.download.protocol.DefaultDownloadAbilityProtocol", cl);
            if (p == null) { ModuleLog.line(TAG + "protocolo de descarga no cargado"); return; }
            int n = 0;
            for (Method m : p.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (!m.getName().equals("LIZJ") || t.length != 3 || t[0] != String.class || t[1] != String.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (RuntimeSettings.enabled(Prefs.KEY_DOWNLOAD_HQ, false)) {
                            Object aw = find(param.thisObject, 2);
                            String best = aw == null ? null : bestUrl(aw);
                            if (best != null) {
                                param.args[0] = best;
                                if (!loggedHq) { loggedHq = true; ModuleLog.line(TAG + "descarga en máxima calidad: " + lastPick); }
                            }
                        }
                        Object name = param.args[1];
                        boolean broken = name == null || ((String) name).startsWith("null");
                        boolean pretty = RuntimeSettings.enabled(Prefs.KEY_DOWNLOAD_NAMES, false);
                        if (!broken && !pretty) return;
                        Object aweme = find(param.thisObject, 2);
                        if (aweme == null) return;
                        try {
                            String aid = String.valueOf(XposedHelpers.callMethod(aweme, "getAid"));
                            String base = aid;
                            if (pretty) {
                                Object a = XposedHelpers.callMethod(aweme, "getAuthor");
                                Object uid = a == null ? null : XposedHelpers.callMethod(a, "getUniqueId");
                                if (uid != null) base = "@" + uid + "_" + aid;
                            }
                            String ext = "";
                            if (name instanceof String) {
                                int dot = ((String) name).lastIndexOf('.');
                                if (dot >= 0) ext = ((String) name).substring(dot);
                            }
                            param.args[1] = base + ext;
                        } catch (Throwable ignored) {
                        }
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo (" + t.getMessage() + ")");
        }
    }

    private static boolean loggedHq;
    private static String lastPick = "";

    /**
     * Máxima calidad (Tigrik cgmP.saveAddr/pickQuality): de Video.getBitRate() la entrada con mayor
     * getVideoHeight() y, a igual altura, mayor getBitRate(); se descartan H.266 (bytevc2).
     */
    static String bestUrl(Object aweme) {
        try {
            Object video = XposedHelpers.callMethod(aweme, "getVideo");
            Object list = video == null ? null : XposedHelpers.callMethod(video, "getBitRate");
            if (!(list instanceof java.util.List)) return null;
            String url = null;
            long bestRank = -1;
            for (Object b : (java.util.List<?>) list) {
                if (b == null) continue;
                Object addr = XposedHelpers.callMethod(b, "getPlayAddr");
                Object urls = addr == null ? null : XposedHelpers.callMethod(addr, "getUrlList");
                if (!(urls instanceof java.util.List) || ((java.util.List<?>) urls).isEmpty()) continue;
                String u = String.valueOf(((java.util.List<?>) urls).get(0));
                if (u.contains("bytevc2")) continue;
                long h = num(b, "getVideoHeight"), br = num(b, "getBitRate");
                long rank = h * 100_000_000L + br;
                if (rank > bestRank) {
                    bestRank = rank;
                    url = u;
                    lastPick = h + "p, " + (br / 1000) + " kbps, " + XposedHelpers.callMethod(b, "getGearName");
                }
            }
            return url;
        } catch (Throwable t) {
            return null;
        }
    }

    private static long num(Object o, String m) {
        try {
            Object v = XposedHelpers.callMethod(o, m);
            return v instanceof Number ? ((Number) v).longValue() : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static Object find(Object o, int depth) {
        if (o == null || awemeClass == null || depth < 0) return null;
        for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (f.getType().isPrimitive() || f.getType() == String.class || Modifier.isStatic(f.getModifiers())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(o);
                    if (v == null) continue;
                    if (awemeClass.isInstance(v)) return v;
                    if (depth > 0 && !(v instanceof java.util.Collection) && !(v instanceof java.util.Map)
                            && !(v instanceof android.content.Context)) {
                        Object r = find(v, depth - 1);
                        if (r != null) return r;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }
}
