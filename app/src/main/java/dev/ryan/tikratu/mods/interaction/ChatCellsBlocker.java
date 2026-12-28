package dev.ryan.tikratu.mods.interaction;

import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Hora en cada mensaje (Tigrik bruK → MessageTimes) y doble check de leído (cWVB → ReadTicks).
 * Enganches en las celdas del chat: IMSkeletonLayoutReusedUISlotAssem.ku(item, x),
 * SkeletonLayoutReusedUISlotAssem.c2(item), InlineLabelReusedSkeletonUIContent.eu/vu y
 * SingleChatMessageStatusReusedSkeletonUIContent.eu.
 */
public class ChatCellsBlocker {
    private static final String TAG = "(TikRatu | Chat): ";
    private static final String P = "com.ss.android.ugc.aweme.im.sdk.chat.";
    private static final Map<Class<?>, Field> HOLDERS = new ConcurrentHashMap<>();

    public void block(ClassLoader cl) {
        boolean times = RuntimeSettings.enabled(Prefs.KEY_MESSAGE_TIMES, false);
        boolean ticks = RuntimeSettings.enabled(Prefs.KEY_READ_TICKS, false);
        if (!times && !ticks) return;
        int n = 0;
        if (times) {
            n += row(cl, P + "messagelist.skeleton.cell.IMSkeletonLayoutReusedUISlotAssem", "ku", 2);
            n += row(cl, P + "messagelist.skeleton.cell.SkeletonLayoutReusedUISlotAssem", "c2", 1);
        }
        if (ticks) {
            n += each(cl, P + "ui.slots.InlineLabelReusedSkeletonUIContent", "eu", 2, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    ReadTicks.model(p.args[0], p.args[1]);
                }
            });
            n += each(cl, P + "ui.slots.InlineLabelReusedSkeletonUIContent", "vu", 1, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args[0] instanceof CharSequence) p.args[0] = ReadTicks.label((CharSequence) p.args[0]);
                }
            });
            n += each(cl, P + "ui.slots.SingleChatMessageStatusReusedSkeletonUIContent", "eu", 2, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object v = XposedHelpers.callMethod(p.thisObject, "getContainerView");
                        if (v instanceof View) ReadTicks.view((View) v);
                    } catch (Throwable ignored) {
                    }
                }
            });
        }
        ModuleLog.line(TAG + "hooked celdas del chat (" + n + ")");
    }

    private int row(ClassLoader cl, String cls, String name, int params) {
        return each(cl, cls, name, params, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                Object h = holder(p.thisObject);
                if (h != null) MessageTimes.before(h);
            }

            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                Object h = holder(p.thisObject);
                if (h != null) MessageTimes.bind(h, p.args[0]);
            }
        });
    }

    private int each(ClassLoader cl, String cls, String name, int params, XC_MethodHook h) {
        Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
        if (c == null) return 0;
        int n = 0;
        for (Method m : c.getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != params || m.getReturnType() != void.class) continue;
            XposedBridge.hookMethod(m, h);
            n++;
        }
        return n;
    }

    /** Campo perezoso (getValue) que entrega la fila del chat (InterceptingConstraintLayout). */
    private static Object holder(Object assem) {
        Class<?> k = assem.getClass();
        Field f = HOLDERS.get(k);
        try {
            if (f != null) return f.get(assem);
            for (Class<?> c = k; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field x : c.getDeclaredFields()) {
                    if (x.getType().isPrimitive() || Modifier.isStatic(x.getModifiers())) continue;
                    x.setAccessible(true);
                    Object v = x.get(assem);
                    if (v == null) continue;
                    try {
                        Method g = v.getClass().getMethod("getValue");
                        Object r = g.invoke(v);
                        if (r instanceof ViewGroup && r.getClass().getName().endsWith("InterceptingConstraintLayout")) {
                            HOLDERS.put(k, x);
                            return v;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
