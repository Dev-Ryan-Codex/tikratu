package dev.ryan.tikratu.mods.ui;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicBoolean;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Expandir solas "Actividad" y "Nuevos seguidores" (Tigrik ebum.collapseActivity): antes de
 * NotificationWidgetContainer.ku / FollowerWidgetContainer.ku su indicador de plegado
 * (boolean o AtomicBoolean, buscado por tipo) pasa a false.
 */
public class InboxExpandBlocker {
    public void block(ClassLoader cl) {
        int n = 0;
        for (String c : new String[]{"com.ss.android.ugc.aweme.notification.v2.widget.container.NotificationWidgetContainer",
                "com.ss.android.ugc.aweme.inbox.followerv2.FollowerWidgetContainer"}) {
            Class<?> k = XposedHelpers.findClassIfExists(c, cl);
            if (k == null) continue;
            final Field flag = collapseFlag(k);
            if (flag == null) continue;
            XposedBridge.hookAllMethods(k, "ku", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!RuntimeSettings.enabled(Prefs.KEY_INBOX_EXPAND, false)) return;
                    try {
                        if (flag.getType() == boolean.class) flag.setBoolean(param.thisObject, false);
                        else ((AtomicBoolean) flag.get(param.thisObject)).set(false);
                    } catch (Throwable ignored) {
                    }
                }
            });
            n++;
        }
        ModuleLog.line("(TikRatu | Bandeja): hooked expandir actividad (" + n + ")");
    }

    private static Field collapseFlag(Class<?> k) {
        Field atomic = null, bool = null;
        int na = 0, nb = 0;
        for (Field f : k.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (f.getType() == AtomicBoolean.class) { atomic = f; na++; }
            else if (f.getType() == boolean.class) { bool = f; nb++; }
        }
        Field r = na == 1 ? atomic : nb == 1 ? bool : null;
        if (r != null) r.setAccessible(true);
        return r;
    }
}
