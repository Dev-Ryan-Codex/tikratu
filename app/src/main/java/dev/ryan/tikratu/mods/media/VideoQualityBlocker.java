package dev.ryan.tikratu.mods.media;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;

import java.util.ArrayList;
import java.util.List;

import dev.ryan.tikratu.Xposed.RuntimeSettings;
import dev.ryan.tikratu.compat.XC_MethodHook;
import dev.ryan.tikratu.compat.XposedBridge;
import dev.ryan.tikratu.compat.XposedHelpers;
import dev.ryan.tikratu.utils.Prefs;
import dev.ryan.tikratu.utils.log.ModuleLog;

/**
 * Calidad de vídeo (Tigrik 2.0.0: baDG.cap, nativo): antes de que TikTok guarde la lista de
 * calidades (SimVideo / SimVideoUrlModel.setBitRate(List)) se deja solo la de mayor bitrate,
 * según la red actual; "Forzar H.264" quita las variantes H.265 (bytevc1) si queda alguna H.264.
 */
public class VideoQualityBlocker {
    private static final String TAG = "(TikRatu | Calidad): ";

    public void block(ClassLoader cl) {
        int n = 0;
        for (String c : new String[]{"com.ss.android.ugc.playerkit.simapicommon.model.SimVideo",
                "com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel"}) {
            try {
                Class<?> k = XposedHelpers.findClassIfExists(c, cl);
                if (k == null) continue;
                XposedHelpers.findAndHookMethod(k, "setBitRate", List.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Object l = param.args[0];
                        if (l instanceof List && ((List<?>) l).size() > 1) param.args[0] = filter((List<?>) l);
                    }
                });
                n++;
            } catch (Throwable t) {
                ModuleLog.line(TAG + "fallo " + c + " (" + t.getMessage() + ")");
            }
        }
        ModuleLog.line(TAG + "hooked setBitRate (" + n + ")");
    }

    private static boolean onWifi() {
        try {
            Context ctx = RuntimeSettings.context();
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return nc != null && (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
        } catch (Throwable t) {
            return false;
        }
    }

    private static int num(Object o, String m) {
        try {
            Object v = XposedHelpers.callMethod(o, m);
            return v instanceof Number ? ((Number) v).intValue() : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static List<?> filter(List<?> in) {
        boolean h264 = RuntimeSettings.enabled(Prefs.KEY_FORCE_H264, false);
        boolean max = onWifi() ? RuntimeSettings.enabled(Prefs.KEY_QUALITY_MAX_WIFI, false)
                : RuntimeSettings.enabled(Prefs.KEY_QUALITY_MAX_MOBILE, false);
        if (!h264 && !max) return in;
        List<Object> list = new ArrayList<>(in);
        if (h264) {
            List<Object> avc = new ArrayList<>();
            for (Object b : list) if (b != null && num(b, "getIsBytevc1") != 1) avc.add(b);
            if (!avc.isEmpty()) list = avc;
        }
        if (max) {
            Object best = null;
            int bestRate = -1;
            for (Object b : list) {
                int r = b == null ? -1 : num(b, "getBitRate");
                if (r > bestRate) { bestRate = r; best = b; }
            }
            if (best != null) {
                List<Object> one = new ArrayList<>(1);
                one.add(best);
                list = one;
            }
        }
        return list;
    }
}
