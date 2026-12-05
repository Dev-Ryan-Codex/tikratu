package dev.ryan.tikratu.mods.media;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/* JADX INFO: loaded from: classes7.dex */
public class WatermarkBlocker {
    private static final int ACL_CODE_ALLOWED = 0;
    private static final String ACL_COMMON_SHARE_CLASS = "com.ss.android.ugc.aweme.feed.model.ACLCommonShare";
    private static final int ACL_SHOW_TYPE_ALLOWED = 2;
    private static final String AWEME_CLASS = "com.ss.android.ugc.aweme.feed.model.Aweme";
    private static final long RESOLVE_TIMEOUT_MS = 2500;
    private static final int TRANSCODE_NO_WATERMARK = 1;
    private static final String VIDEO_CLASS = "com.ss.android.ugc.aweme.feed.model.Video";
    private static final String[] CLEAN_ADDR_GETTERS = {"getNewDownloadAddr", "getUIAlikeDownloadAddr", "getCaptionDownloadAddr"};
    /** Resultados de tikwm (incluye fallos como ""), para no repetir la peticion de red. */
    private static final Map<String, String> RESOLVED = Collections.synchronizedMap(new java.util.LinkedHashMap<String, String>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > 32;
        }
    });
    private static final Map<Object, String> shareUrlByVideo = Collections.synchronizedMap(new WeakHashMap());
    /** Hilo de red bajo demanda: se crea en la primera peticion y muere tras 30 s sin uso. */
    private static final ExecutorService NETWORK_EXECUTOR = newNetworkExecutor();

    private static ExecutorService newNetworkExecutor() {
        java.util.concurrent.ThreadPoolExecutor ex = new java.util.concurrent.ThreadPoolExecutor(
                1, 1, 30, TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<Runnable>(), r -> {
                    Thread t = new Thread(r, "TikRatu-tikwm");
                    t.setDaemon(true);
                    return t;
                });
        ex.allowCoreThreadTimeOut(true);
        return ex;
    }

    public void block(ClassLoader classLoader) {
        hookAclConst(classLoader, "getCode", 0);
        hookAclConst(classLoader, "getShowType", 2);
        try {
            XposedHelpers.findAndHookMethod(ACL_COMMON_SHARE_CLASS, classLoader, "getTranscode", new Object[]{new XC_MethodHook() { // from class: dev.ryan.tikratu.mods.media.WatermarkBlocker.1
                protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                    if (RuntimeSettings.enabled(Prefs.KEY_WATERMARK_BLOCKER, true)) {
                        param.setResult(1);
                    }
                }
            }});
            ModuleLog.line("(TikRatu | WatermarkBlocker): hooked com.ss.android.ugc.aweme.feed.model.ACLCommonShare.getTranscode() -> 1");
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | WatermarkBlocker): no se pudo hookear getTranscode (" + t.getMessage() + ")");
        }
        try {
            final java.lang.reflect.Method getShareUrl = XposedHelpers.findMethodExact(AWEME_CLASS, classLoader, "getShareUrl");
            XposedHelpers.findAndHookMethod(AWEME_CLASS, classLoader, "getVideo", new Object[]{new XC_MethodHook() {
                // Camino muy caliente (se llama en cada bind/scroll): sin reflexion
                // por nombre, sin trabajo si el toggle esta apagado o ya se guardo.
                protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                    Object video = param.getResult();
                    if (video == null || !RuntimeSettings.enabled(Prefs.KEY_WATERMARK_BLOCKER, true)
                            || WatermarkBlocker.shareUrlByVideo.containsKey(video)) {
                        return;
                    }
                    try {
                        Object shareUrl = getShareUrl.invoke(param.thisObject);
                        if ((shareUrl instanceof String) && !((String) shareUrl).isEmpty()) {
                            WatermarkBlocker.shareUrlByVideo.put(video, (String) shareUrl);
                        }
                    } catch (Throwable th) {
                    }
                }
            }});
        } catch (Throwable t2) {
            ModuleLog.line("(TikRatu | WatermarkBlocker): no se pudo hookear com.ss.android.ugc.aweme.feed.model.Aweme.getVideo() (" + t2.getMessage() + ")");
        }
        try {
            XposedHelpers.findAndHookMethod(VIDEO_CLASS, classLoader, "getDownloadAddr", new Object[]{new XC_MethodHook() { // from class: dev.ryan.tikratu.mods.media.WatermarkBlocker.3
                protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                    if (!RuntimeSettings.enabled(Prefs.KEY_WATERMARK_BLOCKER, true)) {
                        return;
                    }
                    Object video = param.thisObject;
                    // Alternativas sin marca de agua, en orden; se evaluan solo hasta la primera valida.
                    for (String getter : CLEAN_ADDR_GETTERS) {
                        Object addr = WatermarkBlocker.safeCall(video, getter);
                        if (addr != null) {
                            param.setResult(addr);
                            return;
                        }
                    }
                    Object original = param.getResult();
                    String shareUrl = WatermarkBlocker.shareUrlByVideo.get(video);
                    if (shareUrl != null && original != null) {
                        String cleanUrl = WatermarkBlocker.resolveCached(shareUrl);
                        if (cleanUrl != null) {
                            try {
                                XposedHelpers.callMethod(original, "setUrlList", new Object[]{Collections.singletonList(cleanUrl)});
                                return;
                            } catch (Throwable t3) {
                                ModuleLog.line("(TikRatu | WatermarkBlocker): fallo aplicando URL de tikwm (" + t3.getMessage() + ")");
                            }
                        }
                    }
                    Object noWatermarkAddr = WatermarkBlocker.safeCall(video, "getDownloadNoWatermarkAddr");
                    if (noWatermarkAddr != null) {
                        param.setResult(noWatermarkAddr);
                    }
                }
            }});
            ModuleLog.line("(TikRatu | WatermarkBlocker): hooked com.ss.android.ugc.aweme.feed.model.Video.getDownloadAddr()");
        } catch (Throwable t3) {
            ModuleLog.line("(TikRatu | WatermarkBlocker): fallo el hook (" + t3.getMessage() + ")");
        }
    }

    private void hookAclConst(ClassLoader classLoader, String method, final int value) {
        try {
            XposedHelpers.findAndHookMethod(ACL_COMMON_SHARE_CLASS, classLoader, method, new Object[]{new XC_MethodHook() { // from class: dev.ryan.tikratu.mods.media.WatermarkBlocker.4
                protected void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
                    if (RuntimeSettings.enabled(Prefs.KEY_WATERMARK_BLOCKER, true)) {
                        param.setResult(Integer.valueOf(value));
                    }
                }
            }});
            ModuleLog.line("(TikRatu | WatermarkBlocker): hooked com.ss.android.ugc.aweme.feed.model.ACLCommonShare." + method + "() -> " + value);
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | WatermarkBlocker): no se pudo hookear " + method + " (" + t.getMessage() + ")");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Object safeCall(Object obj, String method) {
        try {
            return XposedHelpers.callMethod(obj, method, new Object[0]);
        } catch (Throwable th) {
            return null;
        }
    }

    static String resolveCached(String shareUrl) {
        String cached = RESOLVED.get(shareUrl);
        if (cached != null) {
            return cached.isEmpty() ? null : cached;
        }
        String clean = resolveWithTimeout(shareUrl);
        RESOLVED.put(shareUrl, clean != null ? clean : "");
        return clean;
    }

    private static String resolveWithTimeout(final String shareUrl) {
        Future<TikwmResolver.Result> future = NETWORK_EXECUTOR.submit(new Callable() { // from class: dev.ryan.tikratu.mods.media.WatermarkBlocker$$ExternalSyntheticLambda0
            @Override // java.util.concurrent.Callable
            public final Object call() {
                return TikwmResolver.resolve(shareUrl);
            }
        });
        try {
            TikwmResolver.Result result = future.get(RESOLVE_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (result != null) {
                return result.bestVideoUrl();
            }
            return null;
        } catch (TimeoutException e) {
            future.cancel(true);
            ModuleLog.line("(TikRatu | WatermarkBlocker): tikwm.com no respondio en 2500ms, se corta");
            return null;
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | WatermarkBlocker): error esperando tikwm.com (" + t.getMessage() + ")");
            return null;
        }
    }
}
