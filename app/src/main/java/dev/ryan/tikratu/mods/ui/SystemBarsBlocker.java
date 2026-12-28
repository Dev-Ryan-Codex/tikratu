package dev.ryan.tikratu.mods.ui;

import android.app.Activity;
import android.os.Build;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Ocultar barras del sistema (Tigrik 2.0.0, cJ93): pantalla inmersiva en TikTok; las barras
 * aparecen un momento al deslizar desde el borde. Solo se instala si la opción está activa.
 */
public class SystemBarsBlocker {
    private static final String TAG = "(TikRatu | Barras): ";

    public void block(ClassLoader cl) {
        if (!RuntimeSettings.enabled(Prefs.KEY_HIDE_SYSTEM_BARS, false) || Build.VERSION.SDK_INT < 30) return;
        try {
            XposedHelpers.findAndHookMethod(Activity.class, "onWindowFocusChanged", boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!(Boolean) param.args[0] || !RuntimeSettings.enabled(Prefs.KEY_HIDE_SYSTEM_BARS, false)) return;
                    Window w = ((Activity) param.thisObject).getWindow();
                    WindowInsetsController c = w == null ? null : w.getInsetsController();
                    if (c == null) return;
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                }
            });
            ModuleLog.line(TAG + "hooked pantalla inmersiva");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo (" + t.getMessage() + ")");
        }
    }
}
