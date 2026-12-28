package dev.ryan.tikratu.mods.feed;

import android.text.format.DateFormat;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Fechas exactas (Tigrik 2.0.0, clase dA7x):
 * <ul>
 *   <li>Vídeos: VideoAuthorInfoVM.paramSync2StateAccept construye X.08aj(String, int, int, Pair,
 *       String); el último String es el "· hace 2 d". Se cambia por la fecha y hora exactas.</li>
 *   <li>Comentarios: dentro de BaseCommentCell.k9 los formateadores relativos X.0JL9.LJFF(long)
 *       y X.08SQ.LIZJ(long, Context) devuelven la fecha exacta.</li>
 * </ul>
 */
public class ExactTimeBlocker {
    private static final String TAG = "(TikRatu | ExactTime): ";
    private static final ThreadLocal<Object> PARAMS = new ThreadLocal<>();
    private static final ThreadLocal<Integer> IN_COMMENT = new ThreadLocal<>();

    public void block(ClassLoader cl) {
        hookPosts(cl);
        hookComments(cl);
    }

    static String exact(long ms, boolean seconds) {
        Locale l = Locale.getDefault();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        boolean thisYear = c.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR);
        String skel = (thisYear ? "dMMM" : "dMMMyy") + (seconds ? "HHmmss" : "HHmm");
        return new SimpleDateFormat(DateFormat.getBestDateTimePattern(l, skel), l).format(new Date(ms));
    }

    private void hookPosts(ClassLoader cl) {
        try {
            Class<?> vm = XposedHelpers.findClassIfExists(
                    "com.ss.android.ugc.aweme.feed.assem.videoauthorinfo.VideoAuthorInfoVM", cl);
            Class<?> state = XposedHelpers.findClassIfExists("X.08aj", cl);
            if (vm == null || state == null) {
                ModuleLog.line(TAG + "VideoAuthorInfoVM / X.08aj no encontrados");
                return;
            }
            XposedBridge.hookAllMethods(vm, "paramSync2StateAccept", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    PARAMS.set(param.args.length > 1 ? param.args[1] : null);
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    PARAMS.remove();
                }
            });
            int n = 0;
            for (Constructor<?> k : state.getDeclaredConstructors()) {
                Class<?>[] p = k.getParameterTypes();
                if (p.length != 5 || p[0] != String.class || p[4] != String.class) continue;
                XposedBridge.hookMethod(k, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!RuntimeSettings.enabled(Prefs.KEY_EXACT_POST_TIME, false)) return;
                        Object params = PARAMS.get();
                        Object s = param.args[4];
                        if (params == null || !(s instanceof String) || ((String) s).trim().isEmpty()) return;
                        try {
                            Object aweme = XposedHelpers.callMethod(params, "getAweme");
                            long ct = ((Number) XposedHelpers.callMethod(aweme, "getCreateTime")).longValue();
                            if (ct > 0) param.args[4] = "· " + exact(ct * 1000,
                                    RuntimeSettings.enabled(Prefs.KEY_EXACT_TIME_SECONDS, false));
                        } catch (Throwable ignored) {
                        }
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked fecha de publicación (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo vídeos (" + t.getMessage() + ")");
        }
    }

    private void hookComments(ClassLoader cl) {
        try {
            Class<?> cell = XposedHelpers.findClassIfExists(
                    "com.ss.android.ugc.aweme.commentv2.commentlist.powercell.BaseCommentCell", cl);
            if (cell == null) {
                ModuleLog.line(TAG + "BaseCommentCell no cargada");
                return;
            }
            XposedBridge.hookAllMethods(cell, "k9", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Integer d = IN_COMMENT.get();
                    IN_COMMENT.set(d == null ? 1 : d + 1);
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Integer d = IN_COMMENT.get();
                    if (d == null || d <= 1) IN_COMMENT.remove(); else IN_COMMENT.set(d - 1);
                }
            });
            XC_MethodHook fmt = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (IN_COMMENT.get() == null || !RuntimeSettings.enabled(Prefs.KEY_EXACT_COMMENT_TIME, false)) return;
                    Object a = param.args[0];
                    if (a instanceof Long && (Long) a > 0) param.setResult(exact((Long) a, false));
                }
            };
            int n = hookTime(cl, "X.0JL9", "LJFF", fmt) + hookTime(cl, "X.08SQ", "LIZJ", fmt);
            ModuleLog.line(TAG + "hooked hora de comentarios (" + n + " formateadores)");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo comentarios (" + t.getMessage() + ")");
        }
    }

    private static int hookTime(ClassLoader cl, String cls, String name, XC_MethodHook h) {
        Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
        if (c == null) return 0;
        int n = 0;
        for (Method m : c.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getName().equals(name) && m.getReturnType() == String.class && p.length >= 1 && p[0] == long.class) {
                XposedBridge.hookMethod(m, h);
                n++;
            }
        }
        return n;
    }
}
