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
            DownloadPicker.track();
            for (Method m : p.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (!m.getName().equals("LIZJ") || t.length != 3 || t[0] != String.class || t[1] != String.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        String picked = DownloadPicker.chosen(param.thisObject);
                        if (picked != null) {
                            param.args[0] = picked;
                        } else if (RuntimeSettings.enabled(Prefs.KEY_DOWNLOAD_PICKER, true)) {
                            Object aw = find(param.thisObject, 3);
                            if (DownloadPicker.show(param.thisObject, (Method) param.method, param.args.clone(), aw)) {
                                param.setResult(true);
                                return;
                            }
                        }
                        if (picked == null && RuntimeSettings.enabled(Prefs.KEY_DOWNLOAD_HQ, false)) {
                            Object aw = find(param.thisObject, 3);
                            String best = aw == null ? null : bestUrl(aw);
                            if (best != null) param.args[0] = best;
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
            // X.1PKq.LIZIZ arma la cadena de descarga y, si el archivo de salida ya existe
            // (new X.02kg(ruta).exists() → "out path is exits"), no añade el paso de descarga: al repetir
            // una descarga no se llamaba a LIZJ y no salía el panel. Mientras se arma, «no existe».
            Class<?> factory = XposedHelpers.findClassIfExists("X.1PKq", cl);
            Class<?> fileCls = XposedHelpers.findClassIfExists("X.02kg", cl);
            if (factory != null && fileCls != null) {
                for (Method m : factory.getDeclaredMethods()) {
                    if (!Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 1 || m.getReturnType() != void.class) continue;
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam param) {
                            if (!RuntimeSettings.enabled(Prefs.KEY_DOWNLOAD_PICKER, true)) return;
                            BUILDING.set(true);
                            fixOutName(param.args[0]);
                        }
                        @Override protected void afterHookedMethod(MethodHookParam param) { BUILDING.set(false); }
                    });
                    n++;
                }
                Class<?> owner = fileCls;
                Method exists = null;
                for (; owner != null && exists == null; owner = owner.getSuperclass()) {
                    try { exists = owner.getDeclaredMethod("exists"); } catch (NoSuchMethodException ignored) { }
                }
                if (exists != null) {
                    XposedBridge.hookMethod(exists, new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam param) {
                            if (!Boolean.TRUE.equals(BUILDING.get()) || !Boolean.TRUE.equals(param.getResult())) return;
                            String path = String.valueOf(param.thisObject);
                            if (!path.endsWith(".mp4")) return;
                            ModuleLog.line(TAG + "ya existía " + path.substring(path.lastIndexOf('/') + 1) + "; se descarga de nuevo");
                            param.setResult(false);
                        }
                    });
                    n++;
                }
            } else {
                ModuleLog.line(TAG + "sin fábrica de descarga (X.1PKq/X.02kg)");
            }
            // LJIIIIZZ(id, url, nombre, carpeta): true = «ya descargado/en curso» y TikTok no vuelve a
            // llamar a LIZJ, así que el panel no salía al repetir una descarga. Con el panel activo, false.
            for (Method m : p.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (m.getReturnType() != boolean.class || t.length != 4 || t[0] != String.class || t[3] != String.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!Boolean.TRUE.equals(param.getResult())) return;
                        if (!RuntimeSettings.enabled(Prefs.KEY_DOWNLOAD_PICKER, true)) return;
                        ModuleLog.line(TAG + m.getName() + " decía «ya descargado»; se fuerza una nueva descarga");
                        param.setResult(false);
                    }
                });
                n++;
            }
            // La lista de URLs del vídeo (AwemeVideoDownloadAbilityProtocol.LJFF()): la mejor primero.
            Class<?> av = XposedHelpers.findClassIfExists("com.ss.android.ugc.trill.download.protocol.download.AwemeVideoDownloadAbilityProtocol", cl);
            if (av != null) {
                for (Method m : av.getDeclaredMethods()) {
                    if (m.getParameterCount() != 0 || !java.util.List.class.isAssignableFrom(m.getReturnType())) continue;
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        @SuppressWarnings("unchecked")
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (!RuntimeSettings.enabled(Prefs.KEY_DOWNLOAD_HQ, false)) return;
                            Object r = param.getResult();
                            if (!(r instanceof java.util.List)) return;
                            java.util.List<Object> in = (java.util.List<Object>) r;
                            if (!in.isEmpty() && !(in.get(0) instanceof String)) return;
                            Object aw = find(param.thisObject, 3);
                            String best = aw == null ? null : bestUrl(aw);
                            if (best == null) return;
                            java.util.List<Object> out = new java.util.ArrayList<>();
                            out.add(best);
                            for (Object o : in) if (!best.equals(o)) out.add(o);
                            param.setResult(out);
                        }
                    });
                    n++;
                }
            }
            ModuleLog.line(TAG + "hooked (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo (" + t.getMessage() + ")");
        }
    }

    private static final ThreadLocal<Boolean> BUILDING = new ThreadLocal<>();

    /**
     * Nombre de salida del contexto de descarga (X.1PKi: ruta = LIZ() + LJ + LIZIZ). TikTok a veces lo
     * genera como "null.mp4" y, si ya existe en la galería, la nueva descarga no se guarda. Se cambia por
     * ID_hora para que cada descarga tenga su propio archivo.
     */
    static void fixOutName(Object ctx) {
        try {
            String dir = String.valueOf(XposedHelpers.callMethod(ctx, "LIZ"));
            for (String f : new String[]{"LIZIZ", "LJ"}) {
                Field fl = null;
                for (Class<?> c = ctx.getClass(); c != null && fl == null; c = c.getSuperclass()) {
                    try { fl = c.getDeclaredField(f); } catch (NoSuchFieldException ignored) { }
                }
                if (fl == null || fl.getType() != String.class) continue;
                fl.setAccessible(true);
                String v = (String) fl.get(ctx);
                if (v == null || !v.contains(".")) continue;
                String ext = v.substring(v.lastIndexOf('.'));
                boolean broken = v.startsWith("null");
                boolean taken = new java.io.File(dir, v).exists() || new java.io.File(android.os.Environment.getExternalStoragePublicDirectory("DCIM"), "Camera/" + v).exists();
                if (!broken && !taken) continue;
                Object aw = find(ctx, 2);
                String aid = aw == null ? null : String.valueOf(XposedHelpers.callMethod(aw, "getAid"));
                String name = (aid == null || "null".equals(aid) ? "tiktok" : aid) + "_" + System.currentTimeMillis() + ext;
                fl.set(ctx, name);
                ModuleLog.line(TAG + "nombre de salida " + v + " → " + name);
            }
        } catch (Throwable t) {
            ModuleLog.line(TAG + "nombre de salida: " + t);
        }
    }
    private static boolean loggedHq;
    private static String lastPick = "";
    private static String lastDiag = "";

    /**
     * Máxima calidad (Tigrik cgmP.saveAddr/pickQuality): de Video.getBitRate() la entrada con mayor
     * getVideoHeight() y, a igual altura, mayor getBitRate(); se descartan H.266 (bytevc2).
     */
    static String bestUrl(Object aweme) {
        try {
            Object video = XposedHelpers.callMethod(aweme, "getVideo");
            Object list = video == null ? null : XposedHelpers.callMethod(video, "getBitRate");
            lastDiag = "video=" + (video != null) + " calidades=" + (list instanceof java.util.List ? ((java.util.List<?>) list).size() : -1);
            String url = null;
            long bestRank = -1;
            // Orden: mayor altura > H.264 (mejor calidad por archivo y compatible) > mayor bitrate.
            if (list instanceof java.util.List) {
                for (Object b : (java.util.List<?>) list) {
                    if (b == null) continue;
                    String u = firstUrl(XposedHelpers.callMethod(b, "getPlayAddr"));
                    if (u == null || u.contains("bytevc2")) continue;
                    long h = num(b, "getVideoHeight"), br = num(b, "getBitRate");
                    boolean h264 = num(b, "isBytevc1") != 1;
                    long rank = h * 1_000_000_000L + (h264 ? 500_000_000L : 0) + br;
                    if (rank > bestRank) {
                        bestRank = rank;
                        url = u;
                        lastPick = h + "p " + (h264 ? "H.264" : "H.265") + " " + (br / 1000) + " kbps";
                    }
                }
            }
            // La versión H.264 principal no siempre está en la lista de bitrates.
            Object main = video == null ? null : XposedHelpers.callMethod(video, "getPlayAddrH264");
            String mu = firstUrl(main);
            if (mu != null) {
                long h = Math.max(num(main, "getHeight"), num(main, "getWidth") > num(main, "getHeight") ? 0 : num(main, "getHeight"));
                if (h == 0) h = num(video, "getHeight");
                long rank = h * 1_000_000_000L + 500_000_000L + 400_000_000L;
                if (rank > bestRank) {
                    bestRank = rank;
                    url = mu;
                    lastPick = h + "p H.264 (principal)";
                }
            }
            return url;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String firstUrl(Object urlModel) {
        try {
            Object urls = urlModel == null ? null : XposedHelpers.callMethod(urlModel, "getUrlList");
            if (urls instanceof java.util.List && !((java.util.List<?>) urls).isEmpty()) return String.valueOf(((java.util.List<?>) urls).get(0));
        } catch (Throwable ignored) {
        }
        return null;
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
