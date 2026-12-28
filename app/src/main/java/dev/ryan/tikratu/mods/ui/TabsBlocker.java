package dev.ryan.tikratu.mods.ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Ocultar pestañas (Tigrik 2.0.0, aR0i): TabAbilityAssem.xu(X.05Ep, nodos, protocolos) arma la
 * barra inferior y Au(assem, X.05Ep, nodos, protocolos) la superior. Se quitan de ambas listas las
 * posiciones cuya etiqueta (getTag/tag) está oculta; Inicio y "Para ti" nunca se tocan.
 */
public class TabsBlocker {
    private static final String TAG = "(TikRatu | Pestañas): ";
    private static final Set<String> logged = new HashSet<>();

    public void block(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.main.assems.tabs.TabAbilityAssem", cl);
            if (c == null) { ModuleLog.line(TAG + "TabAbilityAssem no existe"); return; }
            XposedBridge.hookAllMethods(c, "xu", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length == 3) filter(param.args, 1, 2, bottomHidden(), "inferior");
                }
            });
            XposedBridge.hookAllMethods(c, "Au", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length == 4) filter(param.args, 2, 3, topHidden(), "superior");
                }
            });
            ModuleLog.line(TAG + "hooked barras de pestañas");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo (" + t.getMessage() + ")");
        }
    }

    private static boolean on(String k) {
        return RuntimeSettings.enabled(k, false);
    }

    private static Set<String> bottomHidden() {
        Set<String> s = new HashSet<>();
        if (on(Prefs.KEY_TAB_HIDE_FRIENDS)) s.add("FRIENDS_TAB");
        if (on(Prefs.KEY_TAB_HIDE_DISCOVER)) { s.add("DISCOVER"); s.add("homepage_explore"); }
        if (on(Prefs.KEY_TAB_HIDE_SHOP)) s.add("SHOP_MALL");
        if (on(Prefs.KEY_TAB_HIDE_CREATE)) s.add("PUBLISH");
        if (on(Prefs.KEY_TAB_HIDE_INBOX)) s.add("NOTIFICATION");
        return s;
    }

    private static Set<String> topHidden() {
        Set<String> s = new HashSet<>();
        if (on(Prefs.KEY_TOPTAB_HIDE_LIVE)) s.add("Live");
        if (on(Prefs.KEY_TOPTAB_HIDE_FRIENDS)) { s.add("FRIENDS_FEED"); s.add("homepage_explore"); }
        if (on(Prefs.KEY_TOPTAB_HIDE_FOLLOWING)) s.add("Following");
        if (on(Prefs.KEY_TOPTAB_HIDE_EXTRAS)) {
            for (String t : new String[]{"homepage_explore", "Stem", "Shop", "Nearby", "Drama", "ai_drama", "Activity", "topics"}) s.add(t);
        }
        return s;
    }

    private static String tagOf(Object o) {
        if (o == null) return null;
        for (String m : new String[]{"getTag", "tag"}) {
            try {
                Object v = XposedHelpers.callMethod(o, m);
                if (v instanceof String) return (String) v;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static void filter(Object[] args, int a, int b, Set<String> hidden, String which) {
        if (!(args[a] instanceof List) || !(args[b] instanceof List)) return;
        List<?> nodes = (List<?>) args[a], protos = (List<?>) args[b];
        for (Object o : nodes) {
            String t = tagOf(o);
            if (t != null && logged.add(which + ":" + t)) ModuleLog.line(TAG + "pestaña " + which + ": " + t);
        }
        if (hidden.isEmpty()) return;
        if (nodes.size() == protos.size()) {
            List<Object> n2 = new ArrayList<>(), p2 = new ArrayList<>();
            for (int i = 0; i < nodes.size(); i++) {
                String t = tagOf(nodes.get(i));
                if (t == null) t = tagOf(protos.get(i));
                if (t != null && hidden.contains(t)) continue;
                n2.add(nodes.get(i));
                p2.add(protos.get(i));
            }
            if (n2.size() == nodes.size() || n2.isEmpty()) return;
            args[a] = n2;
            args[b] = p2;
        } else {
            args[a] = drop(nodes, hidden);
            args[b] = drop(protos, hidden);
        }
    }

    private static List<Object> drop(List<?> in, Set<String> hidden) {
        List<Object> out = new ArrayList<>();
        for (Object o : in) {
            String t = tagOf(o);
            if (t != null && hidden.contains(t)) continue;
            out.add(o);
        }
        return out.isEmpty() ? new ArrayList<>(in) : out;
    }
}
