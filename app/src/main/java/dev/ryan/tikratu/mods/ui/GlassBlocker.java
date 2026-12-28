package dev.ryan.tikratu.mods.ui;

import android.app.Activity;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Liquid Glass (Tigrik 2.0.0, ghyI → LiquidGlass): BottomTabAssemBase.Dt() entrega la barra
 * inferior. Como TikTok puede llamar a Dt() antes de instalar los hooks, se guardan las instancias
 * al crearse y se vuelve a pedir la barra en cada Activity.onResume.
 */
public class GlassBlocker {
    private static final String TAG = "(TikRatu | Glass): ";
    private static final List<WeakReference<Object>> assems = new ArrayList<>();
    private static boolean told;

    public void block(ClassLoader cl) {
        if (!RuntimeSettings.enabled(Prefs.KEY_GLASS_BAR, true) || !LiquidGlass.supported()) return;
        try {
            Class<?> base = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.main.assems.mainfragment.BottomTabAssemBase", cl);
            if (base == null) { ModuleLog.line(TAG + "BottomTabAssemBase no existe"); return; }
            XposedHelpers.findAndHookMethod(base, "Dt", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Object r = param.getResult();
                    if (r instanceof ViewGroup) {
                        if (!told) { told = true; ModuleLog.line(TAG + "barra " + r.getClass().getName()); }
                        LiquidGlass.bar((ViewGroup) r);
                    }
                }
            });
            XposedBridge.hookAllConstructors(base, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    synchronized (assems) { assems.add(new WeakReference<>(param.thisObject)); }
                }
            });
            XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    final Activity a = (Activity) param.thisObject;
                    a.getWindow().getDecorView().post(() -> {
                        List<Object> live = new ArrayList<>();
                        synchronized (assems) {
                            for (WeakReference<Object> w : assems) { Object o = w.get(); if (o != null) live.add(o); }
                        }
                        for (Object o : live) {
                            try { XposedHelpers.callMethod(o, "Dt"); } catch (Throwable ignored) { }
                        }
                    });
                }
            });
            ModuleLog.line(TAG + "hooked BottomTabAssemBase.Dt");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo (" + t.getMessage() + ")");
        }
    }
}
