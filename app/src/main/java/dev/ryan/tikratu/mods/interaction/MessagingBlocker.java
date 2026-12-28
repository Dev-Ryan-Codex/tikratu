package dev.ryan.tikratu.mods.interaction;

import java.lang.reflect.Method;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Mensajes y notificaciones (Tigrik 2.0.0: dkYP, g8zx, ebum):
 * <ul>
 *   <li>Conservar mensajes borrados: X.0Doh.isRecalled() = false (el mensaje sigue visible).</li>
 *   <li>Quitar límites de chats fijados: Conversation.isPinMessageAvailable() = true.</li>
 *   <li>Sin notificaciones de nuevos seguidores / vídeos recomendados: MessageShowHandler.LJIJJLI
 *       descarta la notificación según extra.notificationChannelId.</li>
 *   <li>Sin avisos para activar notificaciones: UniAuthGuidePopupServiceImpl.LIZ() = false.</li>
 * </ul>
 */
public class MessagingBlocker {
    private static final String TAG = "(TikRatu | Mensajes): ";

    public void block(ClassLoader cl) {
        constBool(cl, "X.0Doh", "isRecalled", false, Prefs.KEY_KEEP_UNSENT, "mensajes borrados");
        constBool(cl, "com.bytedance.im.core.conversation.core.model.Conversation", "isPinMessageAvailable", true, Prefs.KEY_IM_LIMITS, "fijar mensajes");
        constBool(cl, "X.0GQZ", "isPinMessageAvailable", true, Prefs.KEY_IM_LIMITS, "fijar mensajes (2)");
        constBool(cl, "com.ss.android.ugc.aweme.unifiedauth.push.UniAuthGuidePopupServiceImpl", "LIZ", false, Prefs.KEY_NO_PUSH_ASK, "avisos de notificaciones");
        hookPushes(cl);
    }

    private static void constBool(ClassLoader cl, String cls, String name, final boolean value, final String key, String what) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists(cls, cl);
            if (c == null) return;
            int n = 0;
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getReturnType() != boolean.class || m.getParameterCount() != 0) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (RuntimeSettings.enabled(key, false)) param.setResult(value);
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked " + what + " (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo " + what + " (" + t.getMessage() + ")");
        }
    }

    private void hookPushes(ClassLoader cl) {
        try {
            Class<?> h = XposedHelpers.findClassIfExists("com.ss.android.ugc.awemepushlib.manager.MessageShowHandler", cl);
            if (h == null) { ModuleLog.line(TAG + "MessageShowHandler no cargado"); return; }
            int n = 0;
            for (Method m : h.getDeclaredMethods()) {
                if (!m.getName().equals("LJIJJLI") || m.getReturnType() != boolean.class || m.getParameterCount() < 2) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        boolean follow = RuntimeSettings.enabled(Prefs.KEY_DROP_FOLLOW_PUSH, false);
                        boolean rec = RuntimeSettings.enabled(Prefs.KEY_DROP_SUGGESTED_PUSH, false);
                        if (!follow && !rec) return;
                        Object ch = null;
                        try {
                            Object extra = XposedHelpers.getObjectField(param.args[1], "extra");
                            ch = extra == null ? null : XposedHelpers.getObjectField(extra, "notificationChannelId");
                        } catch (Throwable ignored) {
                        }
                        if ((follow && "follow_push".equals(ch))
                                || (rec && ch instanceof String && ((String) ch).startsWith("recommend_video_push"))) {
                            param.setResult(false);
                        }
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked notificaciones (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo notificaciones (" + t.getMessage() + ")");
        }
    }
}
