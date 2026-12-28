package dev.ryan.tikratu.mods.privacy;

import android.os.SystemClock;

import java.lang.reflect.Method;
import java.net.SocketException;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Modo fantasma (de Tigrik 2.0.0, clase bUW7):
 * <ul>
 *   <li>Red: en SsHttpCall.getResponseWithInterceptorChain se cortan con "Connection reset"
 *       las peticiones que avisan de leído, visita de perfil, historia vista y tiempo de LIVE.</li>
 *   <li>"Escribiendo...": TypingStatusSenderTimer.LIZIZ(String) no hace nada.</li>
 *   <li>Contadores de reproducción (X.09DC.LIZIZ): no se reportan las historias ni, si se
 *       elige, los vídeos de cuentas que sigues.</li>
 *   <li>LIVE: se retiene la entrada a la sala y la pantalla no se cierra por ENTER_FAILED.</li>
 * </ul>
 */
public class GhostModeBlocker {
    private static final String TAG = "(TikRatu | Ghost): ";
    private static volatile Method requestM, urlM;
    private static volatile long liveEnterHeldAt;
    /** Leído al responder (Tigrik bUW7.readNow): ventana de 15 s tras responder en un chat. */
    private static volatile long readAllowedUntil;

    public void block(ClassLoader cl) {
        hookNetwork(cl);
        hookTyping(cl);
        hookPlayCount(cl);
        hookLiveKeep(cl);
        try {
            // X.16xX en musically 48.3.3, X.19Zp en trill.
            for (String rn : new String[]{"X.16xX", "X.19Zp"}) {
            Class<?> r = XposedHelpers.findClassIfExists(rn, cl);
            if (r != null) {
                for (Method m : r.getDeclaredMethods()) {
                    if (!m.getName().equals("LIZ") || m.getParameterCount() != 0 || m.getReturnType() != void.class) continue;
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (on(Prefs.KEY_GHOST_READ_ON_REPLY)) readAllowedUntil = SystemClock.uptimeMillis() + 15000;
                        }
                    });
                    ModuleLog.line(TAG + "hooked leído al responder (" + rn + ")");
                }
            }
            }
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo leído al responder (" + t.getMessage() + ")");
        }
    }

    private static boolean on(String k) {
        return RuntimeSettings.enabled(k, false);
    }

    private void hookNetwork(ClassLoader cl) {
        try {
            Class<?> call = XposedHelpers.findClassIfExists("com.bytedance.retrofit2.SsHttpCall", cl);
            if (call == null) {
                ModuleLog.line(TAG + "SsHttpCall no existe");
                return;
            }
            XposedBridge.hookAllMethods(call, "getResponseWithInterceptorChain", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    String url = urlOf(param.thisObject);
                    if (url == null) return;
                    String why = blockReason(url);
                    if (why != null) {
                        param.setThrowable(new SocketException("Connection reset"));
                        ModuleLog.line(TAG + "retenido: " + why);
                    }
                }
            });
            ModuleLog.line(TAG + "hooked SsHttpCall (leído, perfiles, historias, LIVE)");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo red (" + t + ")");
        }
    }

    private static String blockReason(String url) {
        if (on(Prefs.KEY_GHOST_READ) && (url.contains("/conversation/mark_read")
                || url.contains("/conversation/batch_mark_read"))
                && SystemClock.uptimeMillis() > readAllowedUntil) return "leído";
        if (on(Prefs.KEY_GHOST_VIEWS) && url.contains("/profile/view_record/add")) return "visita de perfil";
        if (on(Prefs.KEY_GHOST_STORIES) && url.contains("/tiktok/story/view/report/")) return "historia vista";
        if (on(Prefs.KEY_GHOST_LIVE)) {
            if (url.contains("/room/preview_time/report")) return "tiempo de vista previa LIVE";
            if (url.contains("/webcast/room/enter/")) {
                liveEnterHeldAt = SystemClock.elapsedRealtime();
                return "entrada a LIVE";
            }
        }
        if (RuntimeSettings.enabled(Prefs.KEY_AD_BLOCKER, true) && url.contains("/api/ad/splash/")) return "anuncio de inicio";
        return null;
    }

    private static String urlOf(Object call) {
        try {
            Method r = requestM;
            if (r == null) {
                r = call.getClass().getMethod("request");
                requestM = r;
            }
            Object req = r.invoke(call);
            if (req == null) return null;
            Method u = urlM;
            if (u == null) {
                u = req.getClass().getMethod("getUrl");
                urlM = u;
            }
            Object s = u.invoke(req);
            return s instanceof String ? (String) s : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private void hookTyping(ClassLoader cl) {
        try {
            Class<?> timer = XposedHelpers.findClassIfExists(
                    "com.ss.android.ugc.aweme.im.typingindicator.timer.TypingStatusSenderTimer", cl);
            if (timer == null) {
                ModuleLog.line(TAG + "TypingStatusSenderTimer no cargado (módulo de mensajes)");
                return;
            }
            XposedHelpers.findAndHookMethod(timer, "LIZIZ", String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (on(Prefs.KEY_GHOST_TYPING)) param.setResult(null);
                }
            });
            ModuleLog.line(TAG + "hooked TypingStatusSenderTimer.LIZIZ");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo escribiendo (" + t.getMessage() + ")");
        }
    }

    /** X.09DC.LIZIZ(String, int, String, int, Aweme, String, Function1): reporte de reproducción. */
    private void hookPlayCount(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("X.09DC", cl);
            Class<?> aweme = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.feed.model.Aweme", cl);
            if (c == null || aweme == null) {
                ModuleLog.line(TAG + "reporte de reproducción no encontrado");
                return;
            }
            int n = 0;
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length != 7 || p[4] != aweme || p[0] != String.class || p[1] != int.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (skipPlayCount(param.args[4])) param.setResult(null);
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked reporte de reproducción (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo reproducción (" + t.getMessage() + ")");
        }
    }

    private static boolean skipPlayCount(Object aweme) {
        if (aweme == null) return false;
        boolean stories = on(Prefs.KEY_GHOST_STORIES), followed = on(Prefs.KEY_GHOST_FOLLOWED);
        if (!stories && !followed) return false;
        try {
            if (stories) {
                int type = ((Number) XposedHelpers.callMethod(aweme, "getAwemeType")).intValue();
                Object isStory = XposedHelpers.callMethod(aweme, "getIsTikTokStory");
                if (Boolean.TRUE.equals(isStory) || type == 40 || type == 45) return true;
            }
            if (followed) {
                Object author = XposedHelpers.callMethod(aweme, "getAuthor");
                if (author != null) {
                    int fs = ((Number) XposedHelpers.callMethod(author, "getFollowStatus")).intValue();
                    if (fs == 1 || fs == 2) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** LivePlayFragment.mU(estado, String, int): con la entrada retenida no se cierra la sala. */
    private void hookLiveKeep(ClassLoader cl) {
        try {
            Class<?> f = XposedHelpers.findClassIfExists(
                    "com.bytedance.android.livesdk.chatroom.ui.LivePlayFragment", cl);
            if (f == null) return;
            int n = 0;
            for (Method m : f.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length != 3 || !p[0].isEnum() || p[1] != String.class || p[2] != int.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Object st = param.args[0];
                        if (!on(Prefs.KEY_GHOST_LIVE) || !(st instanceof Enum)
                                || !"ENTER_FAILED".equals(((Enum<?>) st).name())) return;
                        long held = liveEnterHeldAt;
                        if (held != 0 && SystemClock.elapsedRealtime() - held <= 15000) param.setResult(null);
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked LivePlayFragment (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo LIVE (" + t.getMessage() + ")");
        }
    }
}
