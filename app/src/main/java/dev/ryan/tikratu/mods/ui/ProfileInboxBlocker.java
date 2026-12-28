package dev.ryan.tikratu.mods.ui;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Perfil y bandeja de entrada (Tigrik 2.0.0: etNr, cT9U, a9Sl):
 * <ul>
 *   <li>Botones del perfil: se quitan de ProfileComponents nav_bar_end_viewer_entrance
 *       (Visitas al perfil) y nav_bar_start_find_friends (Añadir amigos) en X.1LWf.</li>
 *   <li>Menú lateral del perfil: X.0NcL.LIZ(JsonObject, clave) = false para saldo/monedero y Minis.</li>
 *   <li>Bandeja: enable() = false en los inyectores de historias y de cuentas sugeridas.</li>
 * </ul>
 */
public class ProfileInboxBlocker {
    private static final String TAG = "(TikRatu | Perfil): ";
    private static final Set<String> seenKeys = Collections.synchronizedSet(new HashSet<>());

    public void block(ClassLoader cl) {
        hookProfileButtons(cl);
        hookSidebar(cl);
        falseEnable(cl, Prefs.KEY_HIDE_INBOX_STORIES, "historias de la bandeja",
                "com.ss.android.ugc.aweme.inbox.skylight.InboxSkylightWidgetV2Injector");
        falseEnable(cl, Prefs.KEY_HIDE_SUGGESTED_ACCOUNTS, "cuentas sugeridas",
                "com.ss.android.ugc.aweme.inbox.widget.multi.FollowerUserCardLoadingWidgetV2Injector",
                "com.ss.android.ugc.aweme.relation.recuser.inbox.FollowerUserCardWidgetV2Injector",
                "com.ss.android.ugc.aweme.relation.recuser.inbox.NotificationRecommendUserWidgetV2Injector",
                "com.ss.android.ugc.aweme.relation.recuser.inbox.RecommendUserWidgetV2Injector");
        try {
            Class<?> sky = XposedHelpers.findClassIfExists("com.ss.android.ugc.aweme.base.service.SkylightMafServiceImpl", cl);
            if (sky != null) {
                for (Method m : sky.getDeclaredMethods()) {
                    if (m.getReturnType() == boolean.class && (m.getName().equals("LIZJ") || m.getName().equals("LIZLLL"))) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) {
                                if (RuntimeSettings.enabled(Prefs.KEY_HIDE_SUGGESTED_ACCOUNTS, false)) param.setResult(false);
                            }
                        });
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean on(String k) {
        return RuntimeSettings.enabled(k, false);
    }

    private void falseEnable(ClassLoader cl, final String key, String what, String... classes) {
        int n = 0;
        for (String c : classes) {
            Class<?> k = XposedHelpers.findClassIfExists(c, cl);
            if (k == null) continue;
            for (Method m : k.getDeclaredMethods()) {
                if (!m.getName().equals("enable") || m.getReturnType() != boolean.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (on(key)) param.setResult(false);
                    }
                });
                n++;
            }
        }
        ModuleLog.line(TAG + "hooked " + what + " (" + n + ")");
    }

    // ---------- botones del perfil ----------

    private void hookProfileButtons(ClassLoader cl) {
        try {
            final Class<?> comps = XposedHelpers.findClassIfExists(
                    "com.ss.android.ugc.profile.platform.base.data.ProfileComponents", cl);
            Class<?> pu = XposedHelpers.findClassIfExists("com.ss.android.ugc.profile.platform.base.data.ProfileUser", cl);
            if (comps == null || pu == null) {
                ModuleLog.line(TAG + "ProfileComponents / ProfileUser no encontrados");
                return;
            }
            // El nombre ofuscado del procesador cambia entre compilaciones (X.1L3x en musically
            // 48.3.3, X.1LWf en trill): se prueban candidatos y se engancha por tipo de parámetro.
            int n = 0;
            for (String hn : new String[]{"X.1L3x", "X.1LWf", "com.ss.android.ugc.profile.platform.base.assemble.ProfileRootBaseComponent"}) {
                Class<?> host = XposedHelpers.findClassIfExists(hn, cl);
                if (host == null) continue;
                for (Method m : host.getDeclaredMethods()) {
                    boolean takes = false;
                    for (Class<?> t : m.getParameterTypes()) if (t == pu) takes = true;
                    if (!takes) continue;
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            boolean views = on(Prefs.KEY_PROFILE_HIDE_VIEWS), friends = on(Prefs.KEY_PROFILE_HIDE_ADD_FRIENDS);
                            if (!views && !friends) return;
                            for (Object a : param.args) {
                                if (a == null) continue;
                                if (comps.isInstance(a)) prune(a, comps, views, friends, 0);
                                else pruneFields(a, comps, views, friends);
                            }
                        }
                    });
                    n++;
                }
            }
            ModuleLog.line(TAG + "hooked botones del perfil (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo botones (" + t.getMessage() + ")");
        }
    }

    private static void pruneFields(Object o, Class<?> comps, boolean views, boolean friends) {
        for (Field f : o.getClass().getDeclaredFields()) {
            if (!comps.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                prune(f.get(o), comps, views, friends, 0);
            } catch (Throwable ignored) {
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void prune(Object pc, Class<?> comps, boolean views, boolean friends, int depth) {
        if (pc == null || depth > 6) return;
        try {
            Field cf = comps.getField("components");
            Object list = cf.get(pc);
            if (!(list instanceof List) || ((List<?>) list).isEmpty()) return;
            Field nf = comps.getField("componentName");
            List<Object> keep = new ArrayList<>();
            for (Object c : (List<Object>) list) {
                if (comps.isInstance(c)) {
                    Object name = nf.get(c);
                    if ((views && "nav_bar_end_viewer_entrance".equals(name))
                            || (friends && "nav_bar_start_find_friends".equals(name))) continue;
                    prune(c, comps, views, friends, depth + 1);
                }
                keep.add(c);
            }
            if (keep.size() != ((List<?>) list).size()) {
                try {
                    ((List<Object>) list).retainAll(keep);
                } catch (UnsupportedOperationException e) {
                    cf.set(pc, keep);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // ---------- menú lateral ----------

    private void hookSidebar(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("X.0NcL", cl);
            if (c == null) {
                ModuleLog.line(TAG + "menú lateral no encontrado");
                return;
            }
            int n = 0;
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (!m.getName().equals("LIZ") || m.getReturnType() != boolean.class || p.length != 2 || p[1] != String.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Object k = param.args[1];
                        if (!(k instanceof String)) return;
                        String key = ((String) k).toLowerCase(Locale.ROOT);
                        if (seenKeys.add(key)) ModuleLog.line(TAG + "opción del menú lateral: " + key);
                        if ((on(Prefs.KEY_HIDE_MENU_BALANCE) && (key.contains("wallet") || key.contains("balance") || key.contains("coin")))
                                || (on(Prefs.KEY_HIDE_MENU_MINIS) && key.contains("mini"))) {
                            param.setResult(false);
                        }
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked menú lateral (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo menú (" + t.getMessage() + ")");
        }
    }
}
