package dev.ryan.tikratu.mods.feed;

import android.content.Context;
import android.content.SharedPreferences;

import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Vídeos vistos (equivalente a hide_seen_videos de Tigrik, que es nativo): cuando TikTok
 * reporta una reproducción (X.09DC.LIZIZ con el Aweme) se apunta su id; el filtro del feed
 * quita los apuntados. Se guardan 30 días y como mucho 5000, en las prefs de TikTok.
 */
public final class SeenVideos {
    private static final String TAG = "(TikRatu | Seen): ";
    private static final String FILE = "tikratu_seen";
    private static final long KEEP_MS = 30L * 24 * 3600 * 1000;
    private static final int MAX = 5000;
    private static final LinkedHashMap<String, Long> SEEN = new LinkedHashMap<>(256, 0.75f, false);
    private static volatile boolean loaded;
    private static int dirty;

    private SeenVideos() {}

    public static void install(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("X.09DC", cl);
            Class<?> aweme = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.feed.model.Aweme", cl);
            if (c == null || aweme == null) return;
            int n = 0;
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length != 7 || p[4] != aweme || p[0] != String.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!RuntimeSettings.enabled(Prefs.KEY_HIDE_SEEN, false)) return;
                        try {
                            Object aid = XposedHelpers.callMethod(param.args[4], "getAid");
                            if (aid instanceof String) mark((String) aid);
                        } catch (Throwable ignored) {
                        }
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked registro de vistos (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo (" + t.getMessage() + ")");
        }
    }

    private static SharedPreferences prefs() {
        Context ctx = RuntimeSettings.context();
        return ctx == null ? null : ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static void load() {
        if (loaded) return;
        synchronized (SEEN) {
            if (loaded) return;
            SharedPreferences sp = prefs();
            if (sp != null) {
                long cut = System.currentTimeMillis() - KEEP_MS;
                for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                    if (e.getValue() instanceof Long && (Long) e.getValue() > cut) SEEN.put(e.getKey(), (Long) e.getValue());
                }
            }
            loaded = true;
        }
    }

    static void mark(String aid) {
        load();
        synchronized (SEEN) {
            if (SEEN.containsKey(aid)) return;
            SEEN.put(aid, System.currentTimeMillis());
            while (SEEN.size() > MAX) {
                Iterator<String> it = SEEN.keySet().iterator();
                it.next();
                it.remove();
            }
            if (++dirty >= 10) save();
        }
    }

    public static boolean seen(String aid) {
        if (aid == null) return false;
        load();
        synchronized (SEEN) {
            return SEEN.containsKey(aid);
        }
    }

    private static void save() {
        dirty = 0;
        SharedPreferences sp = prefs();
        if (sp == null) return;
        SharedPreferences.Editor ed = sp.edit().clear();
        for (Map.Entry<String, Long> e : SEEN.entrySet()) ed.putLong(e.getKey(), e.getValue());
        ed.apply();
    }
}
