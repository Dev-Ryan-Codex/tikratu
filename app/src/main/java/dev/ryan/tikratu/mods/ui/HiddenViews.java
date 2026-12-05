package dev.ryan.tikratu.mods.ui;

import android.view.View;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Vistas de TikTok que un toggle debe mantener ocultas. TikTok las vuelve a
 * mostrar (cambio de video, animaciones, etc.), asi que no basta con ponerles
 * GONE una vez: se marcan con un tag que guarda la clave del toggle y un unico
 * hook a View.setVisibility fuerza GONE mientras el toggle siga activo.
 */
public final class HiddenViews {
    // Clave de tag: debe ser un id de aplicacion (byte alto >= 2).
    private static final int TAG_KEY = 0x7e0a0001;
    private static volatile boolean guardInstalled;

    private HiddenViews() {
    }

    /** Marca la vista con la clave del toggle y la oculta si esta activo. */
    public static void hide(View view, String prefKey) {
        if (view == null) return;
        view.setTag(TAG_KEY, prefKey);
        // El hook global de setVisibility solo se instala cuando algun toggle
        // que lo necesita esta activo: con todo apagado no hay coste por vista.
        if (RuntimeSettings.enabled(prefKey, false)) {
            installGuard();
            view.setVisibility(View.GONE);
        }
    }

    private static void installGuard() {
        if (guardInstalled) return;
        synchronized (HiddenViews.class) {
            if (guardInstalled) return;
            installGuardLocked();
        }
    }

    private static void installGuardLocked() {
        guardInstalled = true;
        try {
            XposedHelpers.findAndHookMethod(View.class, "setVisibility", new Object[]{Integer.TYPE, new XC_MethodHook() {
                protected void beforeHookedMethod(XC_MethodHook.MethodHookParam param) {
                    // Atajo: ocultar no necesita comprobacion (camino mas frecuente).
                    if (((Integer) param.args[0]) == View.GONE) return;
                    Object key = ((View) param.thisObject).getTag(TAG_KEY);
                    if (key != null && RuntimeSettings.enabled((String) key, false)) {
                        param.args[0] = Integer.valueOf(View.GONE);
                    }
                }
            }});
        } catch (Throwable t) {
            guardInstalled = false;
            ModuleLog.line("(TikRatu | HiddenViews): fallo el hook de View.setVisibility (" + t.getMessage() + ")");
        }
    }
}
