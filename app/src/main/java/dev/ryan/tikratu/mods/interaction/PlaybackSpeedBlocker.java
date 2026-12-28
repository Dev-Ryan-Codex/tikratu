package dev.ryan.tikratu.mods.interaction;

import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/* JADX INFO: loaded from: classes11.dex */
public class PlaybackSpeedBlocker {
    private static final String[] SPEED_SETTERS = {"LIZ"};
    private static final String VIDEO_ENGINE_CLASS = "com.ss.ttvideoengine.TTVideoEngine";
    private static boolean loggedApply;

    public void block(ClassLoader classLoader) {
        XC_MethodHook applyHook = new XC_MethodHook() { // from class: dev.ryan.tikratu.mods.interaction.PlaybackSpeedBlocker.1
            protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                PlaybackSpeedBlocker.this.applySpeed(param.thisObject);
            }
        };
        int hooked = 0;
        String[] strArr = {"play", "start"};
        for (int i = 0; i < 2; i++) {
            String m = strArr[i];
            try {
                XposedHelpers.findAndHookMethod(VIDEO_ENGINE_CLASS, classLoader, m, new Object[]{applyHook});
                hooked++;
            } catch (Throwable t) {
                ModuleLog.line("(TikRatu | PlaybackSpeedBlocker): no se pudo hookear " + m + "() (" + t.getMessage() + ")");
            }
        }
        ModuleLog.line("(TikRatu | PlaybackSpeedBlocker): hooked TTVideoEngine (" + hooked + " métodos play/start)");
        hookChosen(classLoader);
    }

    /** Recordar velocidad (Tigrik byOl.chosen, nativo): X.07sW.LJ(float, Aweme, ...) es la elección del usuario. */
    private void hookChosen(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("X.07sW", cl);
            if (c == null) { ModuleLog.line("(TikRatu | PlaybackSpeedBlocker): selector de velocidad no encontrado"); return; }
            int n = 0;
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length < 2 || p[0] != float.class || !p[1].getName().endsWith(".Aweme")) continue;
                dev.ryan.tikratu.compat.XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!RuntimeSettings.enabled(Prefs.KEY_REMEMBER_SPEED, false)) return;
                        android.content.Context ctx = RuntimeSettings.context();
                        if (ctx != null) ctx.getSharedPreferences("tikratu_speed", 0).edit()
                                .putFloat("speed", (Float) param.args[0]).apply();
                    }
                });
                n++;
            }
            ModuleLog.line("(TikRatu | PlaybackSpeedBlocker): hooked selector de velocidad (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | PlaybackSpeedBlocker): fallo selector (" + t.getMessage() + ")");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applySpeed(Object engine) {
        float speed = currentSpeed();
        if (speed <= 0.0f || speed == 1.0f) {
            return;
        }
        for (String setter : SPEED_SETTERS) {
            try {
                XposedHelpers.callMethod(engine, setter, new Object[]{Float.valueOf(speed), Float.valueOf(1.0f)});
                if (!loggedApply) {
                    loggedApply = true;
                    ModuleLog.line("(TikRatu | PlaybackSpeedBlocker): velocidad forzada a " + speed + "x vía " + setter + "(float,float)");
                    return;
                }
                return;
            } catch (Throwable th) {
            }
        }
        if (!loggedApply) {
            loggedApply = true;
            ModuleLog.line("(TikRatu | PlaybackSpeedBlocker): ningún setter de velocidad conocido funcionó en esta versión");
        }
    }

    private static float currentSpeed() {
        if (RuntimeSettings.enabled(Prefs.KEY_REMEMBER_SPEED, false)) {
            android.content.Context ctx = RuntimeSettings.context();
            float r = ctx == null ? 0f : ctx.getSharedPreferences("tikratu_speed", 0).getFloat("speed", 0f);
            if (r > 0f) return r;
        }
        String v = RuntimeSettings.getString(Prefs.KEY_PLAYBACK_SPEED, Prefs.DEFAULT_PLAYBACK_SPEED);
        try {
            return Float.parseFloat(v.trim());
        } catch (NumberFormatException e) {
            return 1.0f;
        }
    }
}
