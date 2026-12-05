package dev.ryan.tikratu.compat;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedInterface.Chain;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;

/** API-102-backed bridge retaining the project's reviewed before/after callback semantics. */
public final class XposedBridge {
    public static final ClassLoader BOOTCLASSLOADER = XposedBridge.class.getClassLoader();
    private static volatile XposedInterface framework;
    private XposedBridge() {}
    public static void attach(XposedInterface api) { framework = api; }
    public static XposedInterface framework() {
        XposedInterface api = framework;
        if (api == null) throw new IllegalStateException("libxposed API is not attached");
        return api;
    }
    public static void log(String text) { android.util.Log.i("TikRatu", text); }
    public static void log(Throwable t) { android.util.Log.e("TikRatu", String.valueOf(t)); }

    public static XC_MethodHook.Unhook hookMethod(Member member, XC_MethodHook callback) {
        if (!(member instanceof Executable)) throw new IllegalArgumentException("Not executable: " + member);
        if (callback == null) throw new IllegalArgumentException("callback was null");
        // PASSTHROUGH is deliberate: invoke() already isolates callback exceptions with legacy
        // semantics. Under PROTECTIVE the framework would treat a deliberate param.setThrowable()
        // (or an XC_MethodReplacement that throws) as a hooker failure and run the original instead.
        XposedInterface.HookHandle handle = framework().hook((Executable) member)
                .setPriority(callback.priority)
                .setExceptionMode(XposedInterface.ExceptionMode.PASSTHROUGH)
                .intercept(chain -> invoke(callback, chain));
        HANDLES.computeIfAbsent(member, k -> java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>()))
                .put(callback, handle);
        return callback.new Unhook(member, handle);
    }

    /** Live hook handles per member and callback, so {@link #unhookMethod} can remove one (A10). */
    private static final java.util.Map<Member, java.util.Map<XC_MethodHook, XposedInterface.HookHandle>> HANDLES =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Called by {@link XC_MethodHook.Unhook#unhook()} so both removal paths stay consistent. */
    static void forget(Member member, XC_MethodHook callback) {
        java.util.Map<XC_MethodHook, XposedInterface.HookHandle> m = HANDLES.get(member);
        if (m != null) m.remove(callback);
    }
    /**
     * Runs one legacy callback around {@code chain}, matching legacy XposedBridge semantics:
     * <ul>
     *   <li>before throws: log it, clear any early result, call the original (args as mutated);</li>
     *   <li>original throws: the throwable becomes the param's throwable;</li>
     *   <li>after throws: log it, restore the result/throwable seen before the after-callback.</li>
     * </ul>
     * Only the original's (or a callback-set) throwable ever reaches the caller.
     */
    static Object invoke(XC_MethodHook callback, Chain chain) throws Throwable {
        XC_MethodHook.MethodHookParam p = new XC_MethodHook.MethodHookParam();
        p.method = chain.getExecutable(); p.thisObject = chain.getThisObject();
        java.util.List<Object> args = chain.getArgs(); p.args = args.toArray();
        try {
            callback.callBefore(p);
        } catch (Throwable t) {
            logCallbackFailure("before", p, t);
            p.setProceedingResult(null);
            p.returnEarly = false;
        }
        if (!p.returnEarly) {
            try { p.setProceedingResult(chain.proceed(p.args)); }
            catch (Throwable t) { p.setProceedingThrowable(t); }
        }
        Object lastResult = p.getResult();
        Throwable lastThrowable = p.getThrowable();
        try {
            callback.callAfter(p);
        } catch (Throwable t) {
            logCallbackFailure("after", p, t);
            if (lastThrowable == null) p.setProceedingResult(lastResult);
            else p.setProceedingThrowable(lastThrowable);
        }
        return p.getResultOrThrowable();
    }

    private static void logCallbackFailure(String phase, XC_MethodHook.MethodHookParam p, Throwable t) {
        try {
            String where = p.method == null ? "?" : p.method.getDeclaringClass().getName() + "#" + p.method.getName();
            android.util.Log.e("TikRatu", "hook " + phase + "-callback threw in " + where + ": " + t);
        } catch (Throwable ignored) {
            // Logging must never affect the host call (android.util.Log is a stub in JVM tests).
        }
    }

    /** Legacy API: removes {@code callback} from {@code member}; no-op when it isn't hooked there. */
    public static void unhookMethod(Member member, XC_MethodHook callback) {
        if (member == null || callback == null) return;
        java.util.Map<XC_MethodHook, XposedInterface.HookHandle> m = HANDLES.get(member);
        XposedInterface.HookHandle h = m != null ? m.remove(callback) : null;
        if (h != null) h.unhook();
    }
    public static Set<XC_MethodHook.Unhook> hookAllMethods(Class<?> type, String name, XC_MethodHook cb) {
        Set<XC_MethodHook.Unhook> result = new HashSet<>();
        for (Method m : type.getDeclaredMethods()) if (m.getName().equals(name)) result.add(hookMethod(m, cb));
        return result;
    }
    public static Set<XC_MethodHook.Unhook> hookAllConstructors(Class<?> type, XC_MethodHook cb) {
        Set<XC_MethodHook.Unhook> result = new HashSet<>();
        for (Constructor<?> c : type.getDeclaredConstructors()) result.add(hookMethod(c, cb));
        return result;
    }
    /**
     * Calls the original executable, skipping every hook (legacy semantics). The API default
     * invoker type is the FULL chain, which would re-enter this module's own hooks, so ORIGIN is
     * set explicitly. Static methods use {@code invoke(null, ...)}; an existing instance is
     * dispatched non-virtually; a constructor with no instance creates a new object.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static Object invokeOriginalMethod(Member member, Object self, Object[] args) throws Throwable {
        Object[] a = args == null ? new Object[0] : args;
        XposedInterface.Invoker.Type origin = XposedInterface.Invoker.Type.ORIGIN;
        if (member instanceof Method) {
            XposedInterface.Invoker<?, Method> inv = framework().getInvoker((Method) member);
            inv.setType(origin);
            if (Modifier.isStatic(member.getModifiers()) || self == null) return inv.invoke(self, a);
            return inv.invokeSpecial(self, a);
        }
        if (member instanceof Constructor) {
            XposedInterface.CtorInvoker inv = framework().getInvoker((Constructor<?>) member);
            inv.setType(origin);
            if (self == null) return inv.newInstance(a);
            return inv.invokeSpecial(self, a);
        }
        throw new IllegalArgumentException("Unsupported executable: " + member);
    }

    /**
     * API 102 {@code XposedInterface.deoptimize(Executable)}. Kept under the legacy name that
     * {@code mods.piko.Deopt} looks up, so its inlining workaround runs again. Returns false when
     * the framework declines or the member is not an executable.
     */
    public static boolean deoptimizeMethod(Member member) {
        if (!(member instanceof Executable)) return false;
        try { return framework().deoptimize((Executable) member); }
        catch (Throwable t) { return false; }
    }
}
