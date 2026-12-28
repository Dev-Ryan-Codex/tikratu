package dev.ryan.tikratu.mods.interaction;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.SpannableString;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/* JADX INFO: loaded from: C:\Audit\equipos\_analisis\tigrik-48.3.3\mod\classes.dex */
public final class ReadTicks {
    private static final int TIME_TAG = 1298231924;
    private static final int WATCHED = 1298231918;
    private static volatile boolean labelSaid;
    private static volatile boolean readNext;
    private static volatile boolean said;
    private static volatile boolean toldNoLabel;
    public static final String KEY = "read_ticks";
    private static final String SEEN = "✓✓";
    static final String SENT = "✓";
    private static final Map<Class<?>, Object> KIND = new ConcurrentHashMap();
    private static final Object NO_KIND = new Object();
    static final class Chat {
        final Map<TextView, long[]> labels = new java.util.WeakHashMap<>();
        long newest;
        long read;
    }

    private static final Map<String, Chat> CHATS = new HashMap();
    private static final Map<String, Field> FIELDS = new ConcurrentHashMap();

    private ReadTicks() {
    }

    private static Chat chat(String str) {
        Map<String, Chat> map = CHATS;
        Chat chat = map.get(str);
        if (chat != null) {
            return chat;
        }
        Chat chat2 = new Chat();
        map.put(str, chat2);
        return chat2;
    }

    private static Field field(Object obj, String str) throws Exception {
        String str2 = obj.getClass().getName() + "#" + str;
        Field declaredField = FIELDS.get(str2);
        if (declaredField != null) {
            return declaredField;
        }
        for (Class<?> superclass = obj.getClass(); superclass != null && declaredField == null; superclass = superclass.getSuperclass()) {
            try {
                declaredField = superclass.getDeclaredField(str);
            } catch (NoSuchFieldException unused) {
            }
        }
        if (declaredField == null) {
            throw new NoSuchFieldException(str);
        }
        declaredField.setAccessible(true);
        FIELDS.put(str2, declaredField);
        return declaredField;
    }

    public static boolean isEnabled() {
        return dev.ryan.tikratu.Xposed.RuntimeSettings.enabled(dev.ryan.tikratu.utils.Prefs.KEY_READ_TICKS, false);
    }

    private static TextView label(View view, int i) {
        if (view instanceof TextView) {
            return (TextView) view;
        }
        if ((view instanceof ViewGroup) && i <= 3) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                TextView textViewLabel = label(viewGroup.getChildAt(i2), i + 1);
                if (textViewLabel != null) {
                    return textViewLabel;
                }
            }
        }
        return null;
    }

    public static CharSequence label(CharSequence charSequence) {
        if (!readNext) {
            return charSequence;
        }
        readNext = false;
        if (!isEnabled() || charSequence == null || charSequence.length() == 0) {
            return charSequence;
        }
        if (!labelSaid) {
            labelSaid = true;
            ReadTicks.note("read ticks: the read label (\"" + String.valueOf(charSequence) + "\") shown as a double check");
        }
        return seen();
    }

    public static void model(Object obj, Object obj2) {
        boolean z = false;
        readNext = false;
        if (!isEnabled() || obj2 == null) {
            return;
        }
        try {
            Class<?> cls = obj2.getClass();
            Object obj3 = KIND.get(cls);
            if (obj3 == null) {
                obj3 = NO_KIND;
                Field[] declaredFields = cls.getDeclaredFields();
                int length = declaredFields.length;
                int i = 0;
                while (true) {
                    if (i >= length) {
                        break;
                    }
                    Field field = declaredFields[i];
                    if (field.getType().isEnum()) {
                        field.setAccessible(true);
                        obj3 = field;
                        break;
                    }
                    i++;
                }
                KIND.put(cls, obj3);
            }
            if (obj3 instanceof Field) {
                Object obj4 = ((Field) obj3).get(obj2);
                if ((obj4 instanceof Enum) && "READ_STATUS".equals(((Enum) obj4).name())) {
                    z = true;
                }
                readNext = z;
                if (!readNext || obj == null) {
                    return;
                }
                readUpTo(text(obj, "conversationId"), number(obj, "createdAt"));
            }
        } catch (Throwable th) {
            ReadTicks.note("read ticks: model -- " + String.valueOf(th));
        }
    }

    private static long number(Object obj, String str) {
        try {
            Object obj2 = field(obj, str).get(obj);
            if (obj2 instanceof Number) {
                return ((Number) obj2).longValue();
            }
            return 0L;
        } catch (Throwable th) {
            ReadTicks.note("read ticks: " + str + " -- " + String.valueOf(th));
            return 0L;
        }
    }

    static void plainTime(TextView textView) {
        Map<String, Chat> map = CHATS;
        synchronized (map) {
            Iterator<Chat> it = map.values().iterator();
            while (it.hasNext()) {
                it.next().labels.remove(textView);
            }
        }
    }

    private static void readUpTo(String str, long j) {
        if (str == null || j <= 0) {
            return;
        }
        synchronized (CHATS) {
            Chat chat = chat(str);
            if (j <= chat.read) {
                return;
            }
            chat.read = j;
            redraw(chat);
        }
    }

    private static void redraw(Chat chat) {
        for (Map.Entry entry : chat.labels.entrySet()) {
            TextView textView = (TextView) entry.getKey();
            Object tag = textView.getTag(TIME_TAG);
            if (tag instanceof String) {
                long j = ((long[]) entry.getValue())[0];
                textView.setText((j != chat.newest || j <= chat.read) ? (String) tag : String.valueOf(tag) + "  ✓");
            }
        }
    }

    static void replied(Object obj) {
        readUpTo(text(obj, "conversationId"), number(obj, "createdAt"));
    }

    private static CharSequence seen() {
        int i;
        int i2;
        Context context = dev.ryan.tikratu.Xposed.RuntimeSettings.context();
        String strD = "✓✓";
        if (context == null) {
            return strD;
        }
        boolean zWanted = ReadTicks.darkUi(context);
        float f = context.getResources().getDisplayMetrics().density;
        SpannableString spannableString = new SpannableString(strD);
        if (zWanted) {
            i = -1290661358;
            i2 = -1073741825;
        } else {
            i = -855638017;
            i2 = -1089071069;
        }
        spannableString.setSpan(new ePod(i, i2, f * 5.0f, f * 8.0f, 0.0f), 0, 2, 33);
        return spannableString;
    }

    static void sentTime(TextView textView, String str, Object obj) {
        String strText = text(obj, "conversationId");
        long jNumber = number(obj, "createdAt");
        if (strText == null || jNumber <= 0) {
            textView.setText(str);
            return;
        }
        Map<String, Chat> map = CHATS;
        synchronized (map) {
            Chat chat = chat(strText);
            textView.setTag(TIME_TAG, str);
            Iterator<Chat> it = map.values().iterator();
            while (it.hasNext()) {
                it.next().labels.remove(textView);
            }
            chat.labels.put(textView, new long[]{jNumber});
            if (jNumber > chat.newest) {
                chat.newest = jNumber;
            }
            redraw(chat);
        }
    }

    public static void setEnabled(boolean z) {
        SharedPreferences sharedPreferencesPrefs = ReadTicks.tprefs();
        if (sharedPreferencesPrefs != null) {
            sharedPreferencesPrefs.edit().putBoolean("read_ticks", z).apply();
        }
    }

    private static String text(Object obj, String str) {
        try {
            Object obj2 = field(obj, str).get(obj);
            if (obj2 == null) {
                return null;
            }
            return obj2.toString();
        } catch (Throwable th) {
            ReadTicks.note("read ticks: " + str + " -- " + String.valueOf(th));
            return null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void tick(TextView textView) {
        if (isEnabled()) {
            if (!"✓✓".contentEquals(textView.getText())) {
                textView.setText(seen());
            }
            if (said) {
                return;
            }
            said = true;
            ReadTicks.note("read ticks: the read label shown as a double check");
        }
    }

    public static void view(View view) {
        if (!isEnabled() || view == null) {
            return;
        }
        TextView textViewLabel = label(view, 0);
        if (textViewLabel == null) {
            if (toldNoLabel) {
                return;
            }
            toldNoLabel = true;
            ReadTicks.note("read ticks: no text in the status slot -- " + view.getClass().getName());
            return;
        }
        try {
            tick(textViewLabel);
            if (Boolean.TRUE.equals(textViewLabel.getTag(WATCHED))) {
                return;
            }
            textViewLabel.setTag(WATCHED, Boolean.TRUE);
            textViewLabel.getViewTreeObserver().addOnGlobalLayoutListener(() -> ReadTicks.tick(textViewLabel));
        } catch (Throwable th) {
            ReadTicks.note("read ticks: " + String.valueOf(th));
        }
    }

    // ---- TikRatu: sustitutos de las utilidades del mod ----
    static void note(String s) {
        dev.ryan.tikratu.utils.log.ModuleLog.line("(TikRatu | Chat): " + s);
    }

    static android.content.SharedPreferences tprefs() {
        android.content.Context c = dev.ryan.tikratu.Xposed.RuntimeSettings.context();
        return c == null ? null : c.getSharedPreferences("tikratu_chat", android.content.Context.MODE_PRIVATE);
    }

    static boolean darkUi(android.content.Context c) {
        if (c == null) return true;
        int m = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return m == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private static volatile String myUidCache;

    static String myUid() {
        String u = myUidCache;
        if (u != null) return u;
        try {
            ClassLoader cl = dev.ryan.tikratu.Xposed.RuntimeSettings.context().getClassLoader();
            Class<?> sm = cl.loadClass("com.ss.android.ugc.aweme.framework.services.ServiceManager");
            Object inst = sm.getMethod("get").invoke(null);
            Object acc = sm.getMethod("getService", Class.class).invoke(inst, cl.loadClass("com.ss.android.ugc.aweme.IAccountUserService"));
            Object id = acc == null ? null : acc.getClass().getMethod("getCurUserId").invoke(acc);
            if (id != null) myUidCache = String.valueOf(id);
        } catch (Throwable ignored) {
        }
        return myUidCache;
    }

    static String msgIdOf(Object m) {
        try {
            Object v = m.getClass().getMethod("getMsgId").invoke(m);
            return v instanceof Number ? String.valueOf(v) : null;
        } catch (Throwable t) {
            return null;
        }
    }
}
