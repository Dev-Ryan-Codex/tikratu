package dev.ryan.tikratu.mods.ui;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Perfil (Tigrik 2.0.0: fqZJ, bBBI, ebum.filterPromo), reescrito sin el kit de interfaz del mod:
 * <ul>
 *   <li>Estado de seguimiento: CommonInfoBaseUIComponent.Cu() — etiqueta "Te sigue" / "No te sigue"
 *       junto al @usuario (ProfileCommonInfo → getUserRelationInfo).</li>
 *   <li>Copiar datos del perfil: mantener pulsado el @usuario abre un menú (nombre, @usuario, ID,
 *       enlace, biografía).</li>
 *   <li>Sin promociones flotantes: X.09XG.LJ / LJI devuelven null para NormalPendant, TimerPendant,
 *       SunshinePendant, CoinBottomTab y BottomTabBubble.</li>
 * </ul>
 */
public class ProfileExtrasBlocker {
    private static final String TAG = "(TikRatu | Perfil+): ";
    private static final String CHIP = "tikratu_follow_chip";
    private static final String[] PROMOS = {"NormalPendant", "TimerPendant", "SunshinePendant", "CoinBottomTab", "BottomTabBubble"};

    public void block(ClassLoader cl) {
        hookHeader(cl);
        hookPromos(cl);
    }

    private static boolean on(String k) {
        return RuntimeSettings.enabled(k, false);
    }

    private static Object call(Object o, String m) {
        try {
            return o == null ? null : XposedHelpers.callMethod(o, m);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int num(Object v) {
        return v instanceof Number ? ((Number) v).intValue() : 0;
    }

    private void hookHeader(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists(
                    "com.ss.android.ugc.profile.platform.business.header.business.info.business.userinfo.base.CommonInfoBaseUIComponent", cl);
            if (c == null) { ModuleLog.line(TAG + "cabecera del perfil no cargada"); return; }
            XposedBridge.hookAllMethods(c, "Cu", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    boolean status = on(Prefs.KEY_FOLLOW_STATUS), copy = on(Prefs.KEY_COPY_PROFILE);
                    if (!status && !copy) return;
                    try {
                        View v = viewOf(param.thisObject);
                        Object info = infoOf(param.thisObject);
                        if (!(v instanceof TextView) || info == null) return;
                        Object prof = call(info, "getUserProfileInfo"), rel = call(info, "getUserRelationInfo");
                        String uid = str(call(prof, "getUid")), handle = str(call(prof, "getUsername")),
                                name = str(call(prof, "getNickname")), bio = str(call(prof, "getSignature"));
                        if (handle == null) return;
                        String me = myUid(v.getContext());
                        boolean mine = me != null && me.equals(uid);
                        String label = null;
                        if (status && !mine) {
                            int fs = num(call(rel, "getFollowStatus")), fr = num(call(rel, "getFollowerStatus"));
                            if (fr == 1 || fs == 2) label = "Te sigue";
                            else if (fs == 1) label = "No te sigue";
                        }
                        final TextView tv = (TextView) v;
                        final String fLabel = label;
                        tv.post(() -> {
                            if (status) placeChip(tv, fLabel);
                            if (copy) tv.setOnLongClickListener(x -> { copyMenu(tv.getContext(), name, handle, uid, bio); return true; });
                        });
                    } catch (Throwable t) {
                        ModuleLog.line(TAG + "cabecera: " + t);
                    }
                }
            });
            ModuleLog.line(TAG + "hooked cabecera del perfil");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo cabecera (" + t.getMessage() + ")");
        }
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    /** Campo View de BaseUIComponent (la vista del componente). */
    private static View viewOf(Object comp) throws Exception {
        for (Class<?> k = comp.getClass(); k != null; k = k.getSuperclass()) {
            if (!k.getName().endsWith(".BaseUIComponent")) continue;
            for (Field f : k.getDeclaredFields()) {
                if (f.getType() == View.class && !Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    return (View) f.get(comp);
                }
            }
        }
        return null;
    }

    private static Object infoOf(Object comp) throws Exception {
        for (Method m : comp.getClass().getMethods()) {
            if (m.getParameterCount() == 0
                    && m.getReturnType().getName().equals("com.ss.android.ugc.profile.platform.base.data.ProfileCommonInfo")) {
                return m.invoke(comp);
            }
        }
        return null;
    }

    private static String myUidCache;

    private static String myUid(Context ctx) {
        if (myUidCache != null) return myUidCache;
        try {
            ClassLoader cl = ctx.getClassLoader();
            Class<?> sm = cl.loadClass("com.ss.android.ugc.aweme.framework.services.ServiceManager");
            Object inst = sm.getMethod("get").invoke(null);
            Object acc = sm.getMethod("getService", Class.class).invoke(inst, cl.loadClass("com.ss.android.ugc.aweme.IAccountUserService"));
            Object id = acc == null ? null : acc.getClass().getMethod("getCurUserId").invoke(acc);
            if (id != null) myUidCache = String.valueOf(id);
        } catch (Throwable ignored) {
        }
        return myUidCache;
    }

    private static void placeChip(TextView handle, String label) {
        ViewParent p = handle.getParent();
        View anchor = handle;
        for (int i = 0; i < 4 && p instanceof ViewGroup; i++) {
            if (p instanceof LinearLayout) {
                LinearLayout ll = (LinearLayout) p;
                TextView chip = null;
                for (int j = 0; j < ll.getChildCount(); j++) {
                    View c = ll.getChildAt(j);
                    if (CHIP.equals(c.getTag())) chip = (TextView) c;
                }
                if (label == null) {
                    if (chip != null) chip.setVisibility(View.GONE);
                    return;
                }
                if (chip == null) {
                    float d = handle.getResources().getDisplayMetrics().density;
                    chip = new TextView(handle.getContext());
                    chip.setTag(CHIP);
                    chip.setTextSize(12);
                    chip.setPadding((int) (8 * d), (int) (2 * d), (int) (8 * d), (int) (2 * d));
                    GradientDrawable bg = new GradientDrawable();
                    bg.setCornerRadius(10 * d);
                    bg.setColor(0x33888888);
                    chip.setBackground(bg);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                    lp.topMargin = (int) (4 * d);
                    lp.leftMargin = lp.rightMargin = (int) (4 * d);
                    ll.addView(chip, ll.indexOfChild(anchor) + 1, lp);
                }
                chip.setText(label);
                chip.setTextColor(handle.getCurrentTextColor());
                chip.setVisibility(View.VISIBLE);
                return;
            }
            anchor = (View) p;
            p = p.getParent();
        }
    }

    private static void copyMenu(Context ctx, String name, String handle, String uid, String bio) {
        List<String> labels = new ArrayList<>(), values = new ArrayList<>();
        if (name != null) { labels.add("Nombre: " + name); values.add(name); }
        labels.add("Usuario: @" + handle); values.add("@" + handle);
        if (uid != null) { labels.add("ID: " + uid); values.add(uid); }
        labels.add("Enlace del perfil"); values.add("https://www.tiktok.com/@" + handle);
        if (bio != null && !bio.trim().isEmpty()) { labels.add("Biografía"); values.add(bio); }
        new AlertDialog.Builder(ctx).setTitle("Copiar").setItems(labels.toArray(new String[0]), (d, i) -> {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("TikTok", values.get(i)));
            Toast.makeText(ctx, "Copiado", Toast.LENGTH_SHORT).show();
        }).setNegativeButton("Cerrar", null).show();
    }

    private void hookPromos(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("X.09XG", cl);
            if (c == null) return;
            int n = 0;
            for (Method m : c.getDeclaredMethods()) {
                if ((!m.getName().equals("LJ") && !m.getName().equals("LJI")) || m.getParameterCount() == 0
                        || m.getReturnType().isPrimitive() || List.class.isAssignableFrom(m.getReturnType())) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object r = param.getResult();
                        if (r == null || !on(Prefs.KEY_HIDE_PROMOS)) return;
                        String n = r.getClass().getName();
                        if (!n.startsWith("com.bytedance.touchpoint.api.model.")) return;
                        String s = n.substring(n.lastIndexOf('.') + 1);
                        for (String p : PROMOS) if (p.equals(s)) { param.setResult(null); return; }
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + "hooked promociones flotantes (" + n + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "fallo promociones (" + t.getMessage() + ")");
        }
    }
}
