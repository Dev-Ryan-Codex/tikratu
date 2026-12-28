package dev.ryan.tikratu.mods.interaction;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/* JADX INFO: loaded from: C:\Audit\equipos\_analisis\tigrik-48.3.3\mod\classes50.dex */
public final class MessageTimes {
    private static final int TAG = 2114716467;
    private static boolean shown;
    private static boolean toldSent;
    public static final String KEY = "message_times";
    private static final Map<Class<?>, Method> ROOTS = new WeakHashMap();
    private static final Map<Class<?>, List<Field>> PATHS = new WeakHashMap();
    private static final Set<String> SAID = new HashSet();
    private static final Map<ViewGroup, Row> BOUND = new WeakHashMap();
    private static final Map<Class<?>, Method> SENT = new WeakHashMap();
    private static final Map<Class<?>, Boolean> MESSAGE_TYPES = new WeakHashMap();

    private static final class Row {
        final WeakReference<Object> holder;
        final WeakReference<Object> model;

        Row(Object obj, Object obj2) {
            this.holder = new WeakReference<>(obj);
            this.model = new WeakReference<>(obj2);
        }
    }

    private static final class State {
        int bottom;
        final TextView label;
        boolean left;
        int theme;
        boolean valid;

        State(TextView textView, int i) {
            this.label = textView;
            this.bottom = i;
        }
    }

    private MessageTimes() {
    }

    public static void before(Object obj) {
        try {
            ViewGroup viewGroupRoot = root(obj);
            if (viewGroupRoot != null) {
                Object tag = viewGroupRoot.getTag(TAG);
                if (tag instanceof State) {
                    take((State) tag, viewGroupRoot);
                }
            }
        } catch (Throwable th) {
            said(th);
        }
    }

    public static void bind(Object obj, Object obj2) {
        long j;
        String strD = "message times: shown, first under a message from ";
        String strD2 = "a message with no time on it: ";
        try {
            ViewGroup viewGroupRoot = root(obj);
            if (viewGroupRoot != null) {
                Object tag = viewGroupRoot.getTag(TAG);
                String str = null;
                State state = tag instanceof State ? (State) tag : null;
                Object objMessage = message(obj2);
                Map<ViewGroup, Row> map = BOUND;
                synchronized (map) {
                    if (objMessage == null) {
                        map.remove(viewGroupRoot);
                    } else {
                        map.put(viewGroupRoot, new Row(obj, obj2));
                    }
                }
                long jMillis = objMessage == null ? 0L : millis(longOf(objMessage, "createdAt"));
                if (objMessage != null && jMillis == 0) {
                    said(strD2 + longOf(objMessage, "createdAt"));
                }
                boolean zMarked = false;
                if ((!isEnabled() && !zMarked) || jMillis == 0) {
                    if (state != null) {
                        take(state, viewGroupRoot);
                        return;
                    }
                    return;
                }
                if (state == null) {
                    TextView textView = new TextView(viewGroupRoot.getContext());
                    textView.setTextSize(11.0f);
                    textView.setIncludeFontPadding(false);
                    
                    final State state2 = new State(textView, viewGroupRoot.getPaddingBottom());
                    viewGroupRoot.setTag(TAG, state2);
                    viewGroupRoot.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: mg.MessageTimes.1
                        @Override // android.view.View.OnLayoutChangeListener
                        public void onLayoutChange(View view, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
                            if (state2.valid) {
                                MessageTimes.place(view, state2);
                            }
                        }
                    });
                    state = state2;
                }
                dress(state, MessageTimes.darkUi(viewGroupRoot.getContext()));
                String strId = MessageTimes.myUid();
                long jLongOf = longOf(objMessage, "sender");
                state.left = (strId == null || jLongOf <= 0 || Long.toString(jLongOf).equals(strId)) ? false : true;
                if (!state.valid) {
                    state.bottom = viewGroupRoot.getPaddingBottom();
                }
                state.valid = true;
                if (isEnabled()) {
                    j = 0;
                    str = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date(jMillis));
                } else {
                    j = 0;
                }
                if (strId == null || jLongOf <= j || !Long.toString(jLongOf).equals(strId) || str == null || !ReadTicks.isEnabled() || !sent(objMessage)) {
                    if (state.left && ReadTicks.isEnabled()) {
                        ReadTicks.replied(objMessage);
                    }
                    ReadTicks.plainTime(state.label);
                    TextView textView2 = state.label;
                    CharSequence charSequenceWithMark = str;
                    if (zMarked) {
                        charSequenceWithMark = withMark(str);
                    }
                    textView2.setText(charSequenceWithMark);
                } else {
                    ReadTicks.sentTime(state.label, str, objMessage);
                }
                float f = viewGroupRoot.getResources().getDisplayMetrics().density;
                state.label.measure(0, 0);
                viewGroupRoot.setPadding(viewGroupRoot.getPaddingLeft(), viewGroupRoot.getPaddingTop(), viewGroupRoot.getPaddingRight(), state.bottom + ((int) Math.ceil(Math.max(18.0f * f, state.label.getMeasuredHeight() + (f * 2.0f)))));
                viewGroupRoot.getOverlay().remove(state.label);
                viewGroupRoot.getOverlay().add(state.label);
                place(viewGroupRoot, state);
                if (shown) {
                    return;
                }
                shown = true;
                MessageTimes.note(strD + String.valueOf(new Date(jMillis)));
            }
        } catch (Throwable th) {
            said(th);
        }
    }

    private static int contentLeft(ViewGroup viewGroup) {
        View view;
        int width;
        int i = 0;
        int left = 0;
        for (View view2 = viewGroup; i < 4 && (view2 instanceof ViewGroup); view2 = view) {
            ViewGroup viewGroup2 = (ViewGroup) view2;
            view = null;
            int i2 = 0;
            for (int i3 = 0; i3 < viewGroup2.getChildCount(); i3++) {
                View childAt = viewGroup2.getChildAt(i3);
                if (childAt != null && childAt.getVisibility() == 0 && (width = childAt.getWidth() * childAt.getHeight()) > i2) {
                    view = childAt;
                    i2 = width;
                }
            }
            if (view == null) {
                break;
            }
            left += view.getLeft();
            i++;
        }
        return Math.max(viewGroup.getPaddingLeft(), left);
    }

    private static void dress(State state, boolean z) {
        int i = z ? 1 : 2;
        if (state.theme == i) {
            return;
        }
        state.theme = i;
        float f = state.label.getResources().getDisplayMetrics().density;
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setCornerRadius(8.0f * f);
        gradientDrawable.setColor(z ? -1290661358 : -855638017);
        state.label.setBackground(gradientDrawable);
        int iRound = Math.round(5.0f * f);
        int iRound2 = Math.round(f * 1.5f);
        state.label.setPadding(iRound, iRound2, iRound, iRound2);
        state.label.setTextColor(z ? -1073741825 : -1089071069);
    }

    private static boolean has(Class<?> cls, String str) {
        try {
            return cls.getDeclaredField(str).getType() == Long.TYPE;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    public static boolean isEnabled() {
        return dev.ryan.tikratu.Xposed.RuntimeSettings.enabled(dev.ryan.tikratu.utils.Prefs.KEY_MESSAGE_TIMES, false);
    }

    private static boolean isMessage(Class<?> cls) {
        Map<Class<?>, Boolean> map = MESSAGE_TYPES;
        synchronized (map) {
            Boolean bool = map.get(cls);
            if (bool != null) {
                return bool.booleanValue();
            }
            boolean z = has(cls, "createdAt") && has(cls, "msgId") && has(cls, "sender");
            map.put(cls, Boolean.valueOf(z));
            return z;
        }
    }

    private static long longOf(Object obj, String str) {
        try {
            Field declaredField = obj.getClass().getDeclaredField(str);
            declaredField.setAccessible(true);
            return declaredField.getLong(obj);
        } catch (Throwable unused) {
            return 0L;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Object message(Object obj) throws Exception {
        List<Field> listNearest;
        if (obj == null) {
            return null;
        }
        if (isMessage(obj.getClass())) {
            return obj;
        }
        Class<?> cls = obj.getClass();
        Map<Class<?>, List<Field>> map = PATHS;
        synchronized (map) {
            listNearest = map.get(cls);
        }
        if (listNearest == null) {
            listNearest = nearest(obj);
            synchronized (map) {
                map.put(cls, listNearest == null ? new ArrayList<>() : listNearest);
            }
            if (listNearest == null) {
                said("no message inside " + cls.getName());
                return null;
            }
        }
        if (listNearest.isEmpty()) {
            return null;
        }
        for (Field field : listNearest) {
            if (obj == null) {
                return null;
            }
            obj = field.get(obj);
        }
        if (obj == null || !isMessage(obj.getClass())) {
            return null;
        }
        return obj;
    }

    static long millis(long j) {
        if (j <= 0) {
            return 0L;
        }
        if (j > 100000000000000L) {
            j /= 1000;
        } else if (j < 100000000000L) {
            j *= 1000;
        }
        if (j < 946684800000L || j > System.currentTimeMillis() + 86400000L) {
            return 0L;
        }
        return j;
    }

    private static List<Field> nearest(Object obj) throws Exception {
        ArrayList arrayList = new ArrayList();
        ArrayList arrayList2 = new ArrayList();
        arrayList.add(obj);
        arrayList2.add(new ArrayList());
        Set setNewSetFromMap = Collections.newSetFromMap(new IdentityHashMap());
        setNewSetFromMap.add(obj);
        int i = 0;
        while (i < 4 && !arrayList.isEmpty()) {
            ArrayList arrayList3 = new ArrayList();
            ArrayList arrayList4 = new ArrayList();
            for (int i2 = 0; i2 < arrayList.size(); i2++) {
                Object obj2 = arrayList.get(i2);
                for (Class<?> superclass = obj2.getClass(); superclass != null && superclass != Object.class; superclass = superclass.getSuperclass()) {
                    for (Field field : superclass.getDeclaredFields()) {
                        if (!Modifier.isStatic(field.getModifiers()) && !field.getType().isPrimitive()) {
                            field.setAccessible(true);
                            Object obj3 = field.get(obj2);
                            if (obj3 != null && !(obj3 instanceof View) && !(obj3 instanceof CharSequence) && setNewSetFromMap.add(obj3)) {
                                String name = obj3.getClass().getName();
                                if (!name.startsWith("java.") && !name.startsWith("android.")) {
                                    ArrayList arrayList5 = new ArrayList((Collection) arrayList2.get(i2));
                                    arrayList5.add(field);
                                    if (isMessage(obj3.getClass())) {
                                        return arrayList5;
                                    }
                                    arrayList3.add(obj3);
                                    arrayList4.add(arrayList5);
                                }
                            }
                        }
                    }
                }
            }
            i++;
            arrayList = arrayList3;
            arrayList2 = arrayList4;
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void place(View view, State state) {
        int iMax;
        int i;
        state.label.measure(View.MeasureSpec.makeMeasureSpec(Math.max(0, (view.getWidth() - view.getPaddingLeft()) - view.getPaddingRight()), Integer.MIN_VALUE), 0);
        int measuredWidth = state.label.getMeasuredWidth();
        int measuredHeight = state.label.getMeasuredHeight();
        int width = view.getWidth() - view.getPaddingRight();
        if (state.left && (view instanceof ViewGroup)) {
            iMax = Math.max(view.getPaddingLeft(), Math.min(contentLeft((ViewGroup) view), width - measuredWidth));
            i = measuredWidth + iMax;
        } else {
            iMax = Math.max(view.getPaddingLeft(), width - measuredWidth);
            i = width;
        }
        int height = view.getHeight() - state.bottom;
        state.label.layout(iMax, Math.max(0, height - measuredHeight), i, height);
    }

    private static ViewGroup root(Object obj) throws Exception {
        Method method;
        if (obj instanceof ViewGroup) {
            return (ViewGroup) obj;
        }
        if (obj == null) {
            said("no holder of the row's root");
            return null;
        }
        Class<?> cls = obj.getClass();
        Map<Class<?>, Method> map = ROOTS;
        synchronized (map) {
            method = map.get(cls);
            if (method == null) {
                Class[] clsArr = new Class[0];
                method = cls.getMethod("getValue", null);
                method.setAccessible(true);
                map.put(cls, method);
            }
        }
        Object objInvoke = method.invoke(obj, null);
        if (objInvoke instanceof ViewGroup) {
            return (ViewGroup) objInvoke;
        }
        said("the row root came back " + String.valueOf(objInvoke));
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void said(Object obj) {
        String strValueOf = String.valueOf(obj);
        Set<String> set = SAID;
        synchronized (set) {
            if (set.size() >= 12 || !set.add(strValueOf)) {
                return;
            }
            MessageTimes.note("message times: " + strValueOf);
        }
    }

    private static boolean sent(Object obj) {
        Method method;
        try {
            Map<Class<?>, Method> map = SENT;
            synchronized (map) {
                method = map.get(obj.getClass());
                if (method == null) {
                    Class[] clsArr = new Class[0];
                    method = obj.getClass().getMethod("isSuccessStatus", null);
                    map.put(obj.getClass(), method);
                }
            }
            return Boolean.TRUE.equals(method.invoke(obj, null));
        } catch (Throwable th) {
            if (!toldSent) {
                toldSent = true;
                MessageTimes.note("read ticks: sent state -- " + String.valueOf(th));
            }
            return false;
        }
    }

    public static void setEnabled(boolean z) {
        SharedPreferences sharedPreferencesPrefs = MessageTimes.tprefs();
        if (sharedPreferencesPrefs != null) {
            sharedPreferencesPrefs.edit().putBoolean("message_times", z).apply();
        }
    }

    private static void take(State state, ViewGroup viewGroup) {
        if (state.valid) {
            state.valid = false;
            viewGroup.getOverlay().remove(state.label);
            viewGroup.setPadding(viewGroup.getPaddingLeft(), viewGroup.getPaddingTop(), viewGroup.getPaddingRight(), state.bottom);
        }
    }

    static void unsent(final String str) {
        new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: mg.MessageTimes.2
            @Override // java.lang.Runnable
            public void run() {
                ArrayList<Row> arrayList;
                Object objMessage;
                try {
                    synchronized (MessageTimes.BOUND) {
                        arrayList = new ArrayList(MessageTimes.BOUND.values());
                    }
                    for (Row row : arrayList) {
                        Object obj = row.holder.get();
                        Object obj2 = row.model.get();
                        if (obj != null && obj2 != null && (objMessage = MessageTimes.message(obj2)) != null && str.equals(MessageTimes.msgIdOf(objMessage))) {
                            MessageTimes.bind(obj, obj2);
                        }
                    }
                } catch (Throwable th) {
                    MessageTimes.said(th);
                }
            }
        });
    }

    private static CharSequence withMark(String str) {
        String str2;
        String str3 = "Anulado";
        if (str == null) {
            str2 = str3;
        } else {
            str2 = str + " · " + str3;
        }
        SpannableString spannableString = new SpannableString(str2);
        spannableString.setSpan(new ForegroundColorSpan(-1754827), spannableString.length() - str3.length(), spannableString.length(), 33);
        return spannableString;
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
