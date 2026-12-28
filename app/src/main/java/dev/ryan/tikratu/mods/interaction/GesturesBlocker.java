package dev.ryan.tikratu.mods.interaction;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Gestos configurables (Tigrik 2.0.0, e3hP; su lógica es nativa). Acciones:
 * 0 = la de TikTok, 1 = nada, 2 = copiar enlace del vídeo, 3 = copiar ID del vídeo.
 * <ul>
 *   <li>Doble toque: handleDoubleClick(MotionEvent) de BaseListFragmentPanel, DiggPanelComponent y
 *       LandscapeFragmentPanel.</li>
 *   <li>Pulsación larga: X.0BIL.onLongPress(MotionEvent).</li>
 * </ul>
 */
public class GesturesBlocker {
    private static final String TAG = "(TikRatu | Gestos): ";
    private static Class<?> awemeClass;

    public void block(ClassLoader cl) {
        awemeClass = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.feed.model.Aweme", cl);
        int n = 0;
        for (String c : new String[]{"com.ss.android.ugc.aweme.feed.panel.BaseListFragmentPanel",
                "com.ss.android.ugc.feed.platform.panel.digg.DiggPanelComponent",
                "com.ss.android.ugc.aweme.feed.landscape.LandscapeFragmentPanel"}) {
            n += hook(cl, c, "handleDoubleClick", Prefs.KEY_GESTURE_DOUBLE);
        }
        n += hook(cl, "X.0BIL", "onLongPress", Prefs.KEY_GESTURE_LONG);
        ModuleLog.line(TAG + "hooked gestos (" + n + ")");
    }

    private int hook(ClassLoader cl, String cls, String name, final String key) {
        Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
        if (c == null) return 0;
        int n = 0;
        for (Method m : c.getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != 1) continue;
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    int mode = mode(key);
                    if (mode == 0) return;
                    param.setResult(null);
                    if (mode == 2 || mode == 3) copy(param.thisObject, mode == 2);
                }
            });
            n++;
        }
        return n;
    }

    private static int mode(String key) {
        try {
            return Integer.parseInt(RuntimeSettings.getString(key, "0").trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void copy(Object holder, boolean link) {
        Context ctx = RuntimeSettings.context();
        if (ctx == null) return;
        Object aweme = currentAweme(holder, 1);
        if (aweme == null) {
            Toast.makeText(ctx, "No se encontró el vídeo actual", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            String aid = String.valueOf(XposedHelpers.callMethod(aweme, "getAid"));
            String text = aid;
            if (link) {
                Object author = XposedHelpers.callMethod(aweme, "getAuthor");
                Object uid = author == null ? null : XposedHelpers.callMethod(author, "getUniqueId");
                text = "https://www.tiktok.com/@" + (uid == null ? "" : uid) + "/video/" + aid;
            }
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("TikTok", text));
            Toast.makeText(ctx, link ? "Enlace copiado" : "ID copiado", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo al copiar (" + t.getMessage() + ")");
        }
    }

    /** Busca un getter sin argumentos que devuelva Aweme en el objeto o en sus campos. */
    private static Object currentAweme(Object o, int depth) {
        if (o == null || awemeClass == null) return null;
        for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods()) {
                if (m.getParameterCount() != 0 || m.getReturnType() != awemeClass || Modifier.isStatic(m.getModifiers())) continue;
                try {
                    m.setAccessible(true);
                    Object a = m.invoke(o);
                    if (a != null) return a;
                } catch (Throwable ignored) {
                }
            }
        }
        if (depth <= 0) return null;
        for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (f.getType().isPrimitive() || Modifier.isStatic(f.getModifiers())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(o);
                    if (v == null) continue;
                    if (awemeClass.isInstance(v)) return v;
                    Object a = currentAweme(v, depth - 1);
                    if (a != null) return a;
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }
}
