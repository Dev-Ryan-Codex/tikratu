package dev.ryan.tikratu.mods.ui;

import android.view.ViewGroup;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/** Liquid Glass (Tigrik 2.0.0, ghyI → LiquidGlass): BottomTabAssemBase.Dt() entrega la barra inferior. */
public class GlassBlocker {
    public void block(ClassLoader cl) {
        if (!RuntimeSettings.enabled(Prefs.KEY_GLASS_BAR, true) || !LiquidGlass.supported()) return;
        try {
            XposedHelpers.findAndHookMethod("com.ss.android.ugc.aweme.main.assems.mainfragment.BottomTabAssemBase", cl, "Dt",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            Object r = param.getResult();
                            if (r instanceof ViewGroup) LiquidGlass.bar((ViewGroup) r);
                        }
                    });
            ModuleLog.line("(TikRatu | Glass): hooked BottomTabAssemBase.Dt");
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | Glass): fallo (" + t.getMessage() + ")");
        }
    }
}
