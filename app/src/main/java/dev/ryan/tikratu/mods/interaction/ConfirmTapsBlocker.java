package dev.ryan.tikratu.mods.interaction;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.Toast;

import java.lang.reflect.Method;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Confirmación de toques accidentales (Tigrik 2.0.0, clase cnkG): la primera pulsación se
 * ignora y avisa; una segunda pulsación en menos de 3 s ejecuta la acción.
 * <ul>
 *   <li>Seguir: X.0BI6.onClick(View), el "+" del avatar en el feed.</li>
 *   <li>Republicar: UpvoteVideoAssemNew.Wu(String, boolean, Function1).</li>
 *   <li>Compartir/enviar: internalshare OnClickHandler.S9(View, ...).</li>
 * </ul>
 */
public class ConfirmTapsBlocker {
    private static final String TAG = "(TikRatu | Confirm): ";
    private static final long WINDOW_MS = 3000;
    private static final long[] lastTap = new long[4];

    public void block(ClassLoader cl) {
        hookFirst(cl, "X.0BI6", "onClick", 0, Prefs.KEY_CONFIRM_FOLLOW, "seguir");
        hookFirst(cl, "com.ss.android.ugc.aweme.feed.assem.digg.VideoDiggAssem", "Eu", 3, Prefs.KEY_CONFIRM_LIKE, "dar me gusta");
        hookFirst(cl, "com.ss.android.ugc.aweme.upvote.detail.whitebar.UpvoteVideoAssemNew", "Wu", 1,
                Prefs.KEY_CONFIRM_REPOST, "republicar");
        hookFirst(cl, "com.ss.android.ugc.aweme.internalshare.impl.refactor.assem.OnClickHandler", "S9", 2,
                Prefs.KEY_CONFIRM_SHARE, "enviar");
    }

    private void hookFirst(ClassLoader cl, String cls, String name, final int slot, final String key, final String what) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
            if (c == null) {
                ModuleLog.line(TAG + cls + " no cargada (" + what + ")");
                return;
            }
            int n = 0;
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name)) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!RuntimeSettings.enabled(key, false)) return;
                        long now = SystemClock.uptimeMillis();
                        if (now - lastTap[slot] <= WINDOW_MS) {
                            lastTap[slot] = 0;
                            return;
                        }
                        lastTap[slot] = now;
                        param.setResult(null);
                        toast(param.args, "Toca otra vez para " + what);
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked " + cls + "." + name + " (" + n + ", " + what + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo " + what + " (" + t.getMessage() + ")");
        }
    }

    private static void toast(Object[] args, String text) {
        Context ctx = null;
        for (Object a : args) {
            if (a instanceof View) {
                ctx = ((View) a).getContext();
                break;
            }
        }
        if (ctx == null) ctx = RuntimeSettings.context();
        if (ctx != null) Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show();
    }
}
