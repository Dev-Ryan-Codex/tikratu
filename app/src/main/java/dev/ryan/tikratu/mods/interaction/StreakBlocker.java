package dev.ryan.tikratu.mods.interaction;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Rachas automáticas (Tigrik 2.0.0, dh3q — Java, sin nativos):
 * <ul>
 *   <li>Se apuntan las conversaciones cuya racha consulta TikTok (IStreakService.LJIIJJI(String, boolean)).</li>
 *   <li>Cada 15 min con TikTok abierto, a partir de la hora elegida, se revisa cada racha; las que
 *       están en gris (SECONDARY_ACTIVE, a punto de perderse) reciben un "fuego" (spark_v1) con
 *       LightInteractionManager, como mucho una vez al día por chat.</li>
 * </ul>
 */
public class StreakBlocker {
    private static final String TAG = "(TikRatu | Rachas): ";
    private static final String SERVICE = "com.ss.android.ugc.aweme.im.streak.api.IStreakService";
    private static final long ROUND_MS = 15 * 60 * 1000L;
    private static volatile Object service;
    private static volatile Method statusM, fireM;
    private static Handler handler;
    private static volatile boolean hooked;
    private static final String ACTION_WAKE = "dev.ryan.tikratu.STREAK_WAKE";
    private static final long WARM_WAIT = 20_000;
    private static final long WAKE_BUDGET = 50_000;

    public void block(ClassLoader cl) {
        if (!RuntimeSettings.enabled(Prefs.KEY_STREAK_AUTO, false)) return;
        try {
            final Class<?> iface = XposedHelpers.findClassIfExists(SERVICE, cl);
            if (iface == null) { ModuleLog.line(TAG + "IStreakService no existe"); return; }
            HandlerThread t = new HandlerThread("tikratu-streaks");
            t.start();
            handler = new Handler(t.getLooper());
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (service == null) attach(cl, iface);
                        round();
                    } catch (Throwable e) {
                        ModuleLog.line(TAG + "ronda: " + e);
                    }
                    handler.postDelayed(this, ROUND_MS);
                }
            }, 60_000);
            hookWake(cl, iface);
            ModuleLog.line(TAG + "programadas (cada 15 min desde las " + hour() + ":00, y despertar desde TikRatu)");
        } catch (Throwable e) {
            ModuleLog.line(TAG + "fallo (" + e.getMessage() + ")");
        }
    }

    private static int hour() {
        try {
            return Integer.parseInt(RuntimeSettings.getString(Prefs.KEY_STREAK_AUTO_HOUR, "20").trim());
        } catch (Throwable t) {
            return 20;
        }
    }

    private static SharedPreferences prefs() {
        Context ctx = RuntimeSettings.context();
        return ctx == null ? null : ctx.getSharedPreferences("tikratu_streaks", Context.MODE_PRIVATE);
    }

    private static Object serviceManagerGet(ClassLoader cl, String ifaceName) throws Exception {
        Class<?> sm = cl.loadClass("com.ss.android.ugc.aweme.framework.services.ServiceManager");
        Object inst = sm.getMethod("get").invoke(null);
        return sm.getMethod("getService", Class.class).invoke(inst, cl.loadClass(ifaceName));
    }

    /** Toma el servicio de rachas y engancha su implementación para apuntar las conversaciones. */
    private static synchronized void attach(ClassLoader cl, Class<?> iface) throws Exception {
        Object s = serviceManagerGet(cl, SERVICE);
        if (s == null) return;
        service = s;
        if (hooked) return;
        hooked = true;
        int n = 0;
        for (Method m : s.getClass().getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (!m.getName().equals("LJIIJJI") || p.length != 2 || p[0] != String.class || p[1] != boolean.class) continue;
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args[0] instanceof String && param.getResult() != null) remember((String) param.args[0]);
                }
            });
            n++;
        }
        ModuleLog.line(TAG + "servicio " + s.getClass().getName() + " (" + n + " ganchos)");
    }

    /**
     * Despertar desde TikRatu (alarma): TikRatu manda un broadcast explícito a NetworkReceiver.
     * Se retiene el receptor (goAsync) para que Android no congele el proceso, se pone en marcha la
     * mensajería como hace Tigrik (warmUp), se espera a que el servicio de rachas responda y se hace
     * la ronda.
     */
    private void hookWake(final ClassLoader cl, final Class<?> iface) {
        try {
            Class<?> r = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.common.net.NetworkReceiver", cl);
            if (r == null) { ModuleLog.line(TAG + "NetworkReceiver no existe"); return; }
            XposedBridge.hookAllMethods(r, "onReceive", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length < 2 || !(param.args[1] instanceof android.content.Intent)) return;
                    if (!ACTION_WAKE.equals(((android.content.Intent) param.args[1]).getAction())) return;
                    param.setResult(null);
                    final Object pending;
                    Object pr = null;
                    try { pr = XposedHelpers.callMethod(param.thisObject, "goAsync"); } catch (Throwable ignored) { }
                    pending = pr;
                    final Context ctx = (Context) param.args[0];
                    ModuleLog.line(TAG + "despertado por TikRatu");
                    new Thread(() -> {
                        long end = android.os.SystemClock.elapsedRealtime() + WAKE_BUDGET;
                        try {
                            if (service == null) attach(cl, iface);
                            if (service == null || !anyAnswered()) warmUp(cl, ctx);
                            if (service == null) attach(cl, iface);
                            long wait = android.os.SystemClock.elapsedRealtime() + WARM_WAIT;
                            while (service != null && !anyAnswered() && android.os.SystemClock.elapsedRealtime() < wait) {
                                Thread.sleep(2000);
                                if (service == null) attach(cl, iface);
                            }
                            round();
                            long left = end - android.os.SystemClock.elapsedRealtime();
                            if (left > 0) Thread.sleep(Math.min(left, 8000));   // deja salir los envíos
                        } catch (Throwable e) {
                            ModuleLog.line(TAG + "ronda (despertar): " + e);
                        } finally {
                            try { if (pending != null) XposedHelpers.callMethod(pending, "finish"); } catch (Throwable ignored) { }
                        }
                    }, "tikratu-streak-wake").start();
                }
            });
            ModuleLog.line(TAG + "hooked despertar (NetworkReceiver)");
        } catch (Throwable e) {
            ModuleLog.line(TAG + "fallo despertar (" + e.getMessage() + ")");
        }
    }

    /** Hay al menos un chat apuntado cuya racha ya responde el servicio. */
    private static boolean anyAnswered() {
        if (service == null) return false;
        SharedPreferences sp = prefs();
        if (sp == null) return false;
        for (String conv : sp.getStringSet("convos", new HashSet<>())) {
            try {
                if (XposedHelpers.callMethod(service, "LJIIJJI", conv, false) != null) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    /** Pone en marcha la mensajería sin abrir TikTok (Tigrik dh3q.warmUp). */
    private static void warmUp(ClassLoader cl, Context ctx) {
        try {
            Class<?> sm = cl.loadClass("com.ss.android.ugc.aweme.framework.services.ServiceManager");
            Object inst = sm.getMethod("get").invoke(null);
            final Class<?> imIface = cl.loadClass("com.ss.android.ugc.aweme.im.service.IIMService");
            Object im = sm.getMethod("getService", Class.class).invoke(inst, imIface);
            if (im == null) { ModuleLog.line(TAG + "warm: sin servicio de mensajes"); return; }
            final Object[] host = new Object[1];
            Object proxy = java.lang.reflect.Proxy.newProxyInstance(imIface.getClassLoader(), new Class[]{imIface}, (o, m, a) -> {
                if ("initialize".equals(m.getName()) && a != null && a.length == 1) host[0] = a[0];
                Class<?> rt = m.getReturnType();
                if (rt == boolean.class) return false;
                if (rt == int.class || rt == long.class || rt == short.class || rt == byte.class) return 0;
                if (rt == float.class || rt == double.class) return 0;
                if (rt == char.class) return (char) 0;
                return null;
            });
            Object impl = cl.loadClass("com.ss.android.ugc.aweme.im.IMProxyImpl").getDeclaredConstructor().newInstance();
            for (Method m : impl.getClass().getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 1 && p[0] == imIface && !java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
                    m.setAccessible(true);
                    m.invoke(impl, proxy);
                    break;
                }
            }
            if (host[0] != null) {
                for (Method m : im.getClass().getMethods()) {
                    if ("initIM".equals(m.getName()) && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(host[0])) {
                        m.invoke(im, host[0]);
                        ModuleLog.line(TAG + "warm: mensajería iniciada");
                        break;
                    }
                }
            }
            try {
                Class<?> idle = cl.loadClass("com.ss.android.ugc.aweme.im.service.provider.IMService$IdleTask");
                idle.getMethod("run", Context.class).invoke(idle.getConstructor(long.class).newInstance(0L), ctx);
            } catch (Throwable ignored) {
            }
        } catch (Throwable e) {
            ModuleLog.line(TAG + "warm: " + e);
        }
    }

    private static synchronized void remember(String conv) {
        SharedPreferences sp = prefs();
        if (sp == null) return;
        Set<String> cur = sp.getStringSet("convos", new HashSet<>());
        if (cur.contains(conv)) return;
        LinkedHashSet<String> s = new LinkedHashSet<>(cur);
        s.add(conv);
        while (s.size() > 200) s.remove(s.iterator().next());
        sp.edit().putStringSet("convos", new HashSet<>(s)).apply();
    }

    private static String today() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR);
    }

    private static void round() throws Exception {
        if (!RuntimeSettings.enabled(Prefs.KEY_STREAK_AUTO, false) || service == null) return;
        if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < hour()) return;
        SharedPreferences sp = prefs();
        if (sp == null) return;
        List<String> convs = new ArrayList<>(sp.getStringSet("convos", new HashSet<>()));
        if (convs.isEmpty()) {
            ModuleLog.line(TAG + "aún no hay chats con racha apuntados (abre la bandeja de mensajes)");
            return;
        }
        String day = today();
        int grey = 0, sent = 0;
        for (String conv : convs) {
            if (day.equals(sp.getString("sent_" + conv, null))) continue;
            Object data = XposedHelpers.callMethod(service, "LJIIJJI", conv, false);
            if (data == null) continue;
            String st = status(data);
            if (!"SECONDARY_ACTIVE".equals(st)) continue;
            grey++;
            if (fire(conv, peer(conv, data))) {
                sent++;
                sp.edit().putString("sent_" + conv, day).apply();
                Thread.sleep(3000);
            }
        }
        if (grey > 0) ModuleLog.line(TAG + convs.size() + " chats, " + grey + " en gris, " + sent + " fuegos enviados");
    }

    private static String status(Object data) {
        try {
            Method m = statusM;
            if (m == null) {
                for (Method c : service.getClass().getMethods()) {
                    Class<?>[] p = c.getParameterTypes();
                    if (p.length == 1 && p[0].isInstance(data) && c.getReturnType().isEnum()) { m = c; break; }
                }
                if (m == null) return null;
                m.setAccessible(true);
                statusM = m;
            }
            Object r = m.invoke(service, data);
            return r == null ? null : ((Enum<?>) r).name();
        } catch (Throwable t) {
            return null;
        }
    }

    private static String myUid() {
        try {
            ClassLoader cl = service.getClass().getClassLoader();
            Object acc = serviceManagerGet(cl, "com.ss.android.ugc.aweme.IAccountUserService");
            Object id = acc == null ? null : XposedHelpers.callMethod(acc, "getCurUserId");
            return id == null ? null : String.valueOf(id);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String peer(String conv, Object data) {
        String me = myUid();
        List<String> ids = new ArrayList<>();
        try {
            Object list = XposedHelpers.getObjectField(data, "userStreak");
            if (list instanceof List) for (Object u : (List<?>) list) {
                long uid = XposedHelpers.getLongField(u, "uid");
                if (uid != 0) ids.add(String.valueOf(uid));
            }
        } catch (Throwable ignored) {
        }
        if (ids.isEmpty() && conv != null) {
            String[] p = conv.split(":");
            if (p.length == 4) { ids.add(p[2]); ids.add(p[3]); }
        }
        for (String id : ids) if (me == null ? ids.size() == 1 : !id.equals(me)) return id;
        return null;
    }

    private static boolean fire(String conv, String peer) {
        try {
            ClassLoader cl = service.getClass().getClassLoader();
            Class<?> c = cl.loadClass("com.ss.android.ugc.aweme.im.lightinteract.impl.serviceimpl.LightInteractionManager");
            Object inst = null;
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) && f.getType() == c) { f.setAccessible(true); inst = f.get(null); break; }
            }
            if (inst == null) {
                Constructor<?> k = c.getDeclaredConstructor();
                k.setAccessible(true);
                inst = k.newInstance();
            }
            Method m = fireM;
            if (m == null) {
                for (Method x : c.getMethods()) {
                    Class<?>[] p = x.getParameterTypes();
                    if (x.getReturnType() == void.class && p.length == 11 && p[0] == String.class && p[1] == String.class
                            && p[2] == String.class && p[3] == Map.class && p[4] == Map.class) { m = x; break; }
                }
                if (m == null) { ModuleLog.line(TAG + "no hay forma de enviar el fuego en esta versión"); return false; }
                fireM = m;
            }
            Map<String, String> extra = new HashMap<>();
            extra.put("enter_from", "streak_inbox");
            extra.put("enter_method", "auto_streak");
            Object[] args = new Object[11];
            args[0] = "spark_v1";
            args[1] = conv;
            args[2] = peer;
            args[3] = extra;
            Class<?>[] p = m.getParameterTypes();
            for (int i = 4; i < 11; i++) if (p[i].isPrimitive()) args[i] = p[i] == boolean.class ? false : 0;
            m.invoke(inst, args);
            return true;
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fuego no enviado (" + t + ")");
            return false;
        }
    }
}
