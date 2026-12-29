package dev.ryan.tikratu.mods.media;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.log.ModuleLog;

/** Diagnóstico temporal: registra las llamadas de los protocolos de descarga de TikTok. */
public class DownloadTrace {
    private static int lines;

    public void block(ClassLoader cl) {
        for (String c : new String[]{"com.ss.android.ugc.aweme.share.download.protocol.DefaultDownloadAbilityProtocol",
                "com.ss.android.ugc.trill.download.protocol.download.AwemeVideoDownloadAbilityProtocol",
                "com.ss.android.ugc.aweme.share.base.download.configuration.protocol.DownloadAbilityProtocol",
                "com.ss.android.ugc.aweme.share.base.download.configuration.protocol.DownloadUIProtocol",
                "com.ss.android.ugc.aweme.share.base.download.configuration.protocol.DownloadMobProtocol",
                "com.ss.android.ugc.trill.download.protocol.mob.AwemeVideoDownloadMobProtocol",
                "com.ss.android.ugc.trill.download.protocol.mob.AwemeDefaultDownloadMobProtocol"}) {
            Class<?> k = XposedHelpers.findClassIfExists(c, cl);
            if (k == null) { ModuleLog.line("(TikRatu | DLTrace): no " + c); continue; }
            int n = 0;
            for (final Method m : k.getDeclaredMethods()) {
                if (Modifier.isAbstract(m.getModifiers())) continue;
                final String tag = k.getSimpleName() + "." + m.getName();
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        if (lines++ > 600) return;
                        StringBuilder sb = new StringBuilder(tag).append('(');
                        for (Object a : p.args) sb.append(cut(a)).append(" | ");
                        sb.append(") -> ").append(cut(p.getResult()));
                        ModuleLog.line("(TikRatu | DLTrace): " + sb);
                    }
                });
                n++;
            }
            ModuleLog.line("(TikRatu | DLTrace): " + k.getSimpleName() + " " + n + " métodos");
        }
    }

    private static String cut(Object o) {
        if (o == null) return "null";
        String s = String.valueOf(o);
        if (o.getClass().getName().endsWith("Aweme")) s = "Aweme";
        return s.length() > 140 ? s.substring(0, 140) + "…" : s;
    }
}
