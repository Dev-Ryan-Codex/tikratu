package dev.ryan.tikratu.mods.media;

import java.lang.reflect.Method;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Funciones de vídeo, interfaz y privacidad de Tigrik 2.0.0:
 * <ul>
 *   <li>Audio original (dSc3): Aweme.getTranslatedVideo / Audio.getTtsInfos devuelven null.</li>
 *   <li>Sin historial de visualización / búsqueda (amhT): AwemeStatsApi.LIZ/LIZIZ y
 *       X.0Czk.LJII(SearchHistory, String) no hacen nada.</li>
 *   <li>Números sin redondear (g8db): formateadores de contadores (long → String).</li>
 *   <li>Sin brillo forzado (dGFt): PlayerConfigImpl.isForceHdrOff = true.</li>
 *   <li>Barra de progreso siempre (fLBf): setSeekBarShowType(3|4) → 0.</li>
 * </ul>
 */
public class PlayerPrivacyBlocker {
    private static final String TAG = "(TikRatu | Extras): ";

    public void block(ClassLoader cl) {
        nullGetter(cl, "com.ss.android.ugc.aweme.feed.model.Aweme", "getTranslatedVideo", Prefs.KEY_ORIGINAL_AUDIO);
        nullGetter(cl, "com.ss.android.ugc.aweme.feed.model.Audio", "getTtsInfos", Prefs.KEY_ORIGINAL_AUDIO);
        skipVoid(cl, "com.ss.android.ugc.aweme.feed.api.AwemeStatsApi", new String[]{"LIZ", "LIZIZ"}, Prefs.KEY_PRIVACY_NO_WATCH);
        skipVoid(cl, "X.0Czk", new String[]{"LJII"}, Prefs.KEY_PRIVACY_NO_SEARCH);
        hookCounts(cl);
        constTrue(cl, "com.ss.android.ugc.aweme.video.simplayer.PlayerConfigImpl", "isForceHdrOff", Prefs.KEY_NO_FORCED_BRIGHTNESS);
        hookSeekBar(cl);
        hookQuic(cl);
        for (String m : new String[]{"forceWatermarkWhenDownloadAIGC", "addAiChatWatermarkWhenDownload"}) {
            try {
                Class<?> c = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.services.AVPublishServiceImpl", cl);
                if (c == null) break;
                XposedBridge.hookAllMethods(c, m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (on(Prefs.KEY_NO_AI_WATERMARK)) param.setResult(false);
                    }
                });
                ModuleLog.line(TAG + "hooked " + m);
            } catch (Throwable t) {
                ModuleLog.line(TAG + "fallo " + m + " (" + t.getMessage() + ")");
            }
        }
    }

    private static boolean on(String k) {
        return RuntimeSettings.enabled(k, false);
    }

    private void nullGetter(ClassLoader cl, String cls, String name, final String key) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
            if (c == null) { ModuleLog.line(TAG + cls + " no existe"); return; }
            XposedHelpers.findAndHookMethod(c, name, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (on(key)) param.setResult(null);
                }
            });
            ModuleLog.line(TAG + "hooked " + c.getSimpleName() + "." + name);
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo " + name + " (" + t.getMessage() + ")");
        }
    }

    private void skipVoid(ClassLoader cl, String cls, String[] names, final String key) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
            if (c == null) { ModuleLog.line(TAG + cls + " no existe"); return; }
            int n = 0;
            for (Method m : c.getDeclaredMethods()) {
                if (m.getReturnType() != void.class || m.getParameterCount() == 0) continue;
                for (String nm : names) {
                    if (!m.getName().equals(nm)) continue;
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (on(key)) param.setResult(null);
                        }
                    });
                    n++;
                }
            }
            ModuleLog.line(TAG + "hooked " + cls + " (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo " + cls + " (" + t.getMessage() + ")");
        }
    }

    private void constTrue(ClassLoader cl, String cls, String name, final String key) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
            if (c == null) { ModuleLog.line(TAG + cls + " no existe"); return; }
            XposedHelpers.findAndHookMethod(c, name, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (on(key)) param.setResult(true);
                }
            });
            ModuleLog.line(TAG + "hooked " + c.getSimpleName() + "." + name);
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo " + name + " (" + t.getMessage() + ")");
        }
    }

    private void hookCounts(ClassLoader cl) {
        String[][] targets = {{"X.08nr", "LIZ"}, {"X.0Ei8", "LIZIZ"}, {"X.0RSN", "LIZ"}, {"X.0iCB", "LIZ"},
                {"X.0iCD", "LIZ"}, {"X.0iCD", "LIZIZ"}, {"X.16jf", "LIZ"}, {"X.16jg", "LIZ"}};
        XC_MethodHook h = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!on(Prefs.KEY_EXACT_COUNTS)) return;
                Object last = param.args[param.args.length - 1];
                if (last instanceof Long && (Long) last >= 1000) {
                    param.setResult(NumberFormat.getIntegerInstance(Locale.getDefault()).format(last));
                }
            }
        };
        int n = 0;
        for (String[] t : targets) {
            Class<?> c = XposedHelpers.findClassIfExists(t[0], cl);
            if (c == null) continue;
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (!m.getName().equals(t[1]) || m.getReturnType() != String.class || p.length == 0
                        || p[p.length - 1] != long.class || p.length > 2) continue;
                XposedBridge.hookMethod(m, h);
                n++;
            }
        }
        ModuleLog.line(TAG + "hooked contadores exactos (" + n + " formateadores)");
    }

    private void hookSeekBar(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("X.05v5", cl);
            if (c == null) { ModuleLog.line(TAG + "barra de progreso no encontrada"); return; }
            XposedHelpers.findAndHookMethod(c, "setSeekBarShowType", int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!on(Prefs.KEY_SEEKBAR_ALWAYS)) return;
                    int t = (Integer) param.args[0];
                    if (t == 3 || t == 4) param.args[0] = 0;
                }
            });
            ModuleLog.line(TAG + "hooked setSeekBarShowType");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo barra (" + t.getMessage() + ")");
        }
    }
    // ---------- QUIC (akTV) ----------
    private static final int MDL_QUIC = 7352;
    private static final Pattern QUIC_ON = Pattern.compile("\"ttnet_quic_enabled\"\\s*:\\s*(-?[1-9][0-9]*)(?=\\s*[,}])");

    static String noQuic(String json) {
        if (json == null || json.isEmpty() || !on(Prefs.KEY_QUIC_OFF)) return json;
        Matcher m = QUIC_ON.matcher(json);
        if (!m.find()) return json;
        StringBuilder sb = new StringBuilder(json.length());
        int end = 0;
        do {
            sb.append(json, end, m.start(1)).append('0');
            end = m.end();
        } while (m.find());
        return sb.append(json, end, json.length()).toString();
    }

    private void hookQuic(ClassLoader cl) {
        int n = 0;
        try {
            Class<?> mdl = XposedHelpers.findClassIfExists("com.ss.mediakit.medialoader.AVMDLDataLoader", cl);
            if (mdl != null) {
                XposedBridge.hookAllMethods(mdl, "setIntValue", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (on(Prefs.KEY_QUIC_OFF) && param.args.length == 2 && Integer.valueOf(MDL_QUIC).equals(param.args[0])) param.args[1] = 0;
                    }
                });
                XposedBridge.hookAllMethods(mdl, "setConfigureInternal", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!on(Prefs.KEY_QUIC_OFF) || param.args.length == 0 || param.args[0] == null) return;
                        try { XposedHelpers.setIntField(param.args[0], "mEnableTTQuicHeLoader", 0); } catch (Throwable ignored) { }
                    }
                });
                n += 2;
            }
            Class<?> up = XposedHelpers.findClassIfExists("com.ss.bduploader.BDUploadUtil", cl);
            if (up != null) {
                XposedBridge.hookAllMethods(up, "xquicAvalilable", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (on(Prefs.KEY_QUIC_OFF)) param.setResult(false);
                    }
                });
                n++;
            }
            XC_MethodHook jsonOut = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Object r = param.getResult();
                    if (r instanceof String) param.setResult(noQuic((String) r));
                }
            };
            for (String c : new String[]{"com.bytedance.ttnet.cronet.AbsCronetDependAdapter", "X.04Rd", "X.0BQt"}) {
                Class<?> k = XposedHelpers.findClassIfExists(c, cl);
                if (k == null) continue;
                for (Method m : k.getDeclaredMethods()) {
                    if (m.getName().equals("getGetDomainDefaultJSON") && !java.lang.reflect.Modifier.isAbstract(m.getModifiers())) {
                        XposedBridge.hookMethod(m, jsonOut);
                        n++;
                    }
                    if (m.getName().equals("onServerConfigUpdated") && m.getParameterCount() == 1 && !java.lang.reflect.Modifier.isAbstract(m.getModifiers())) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) {
                                if (param.args[0] instanceof String) param.args[0] = noQuic((String) param.args[0]);
                            }
                        });
                        n++;
                    }
                }
            }
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo QUIC (" + t.getMessage() + ")");
        }
        ModuleLog.line(TAG + "hooked QUIC (" + n + ")");
    }
}
