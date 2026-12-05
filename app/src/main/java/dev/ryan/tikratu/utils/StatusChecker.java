package dev.ryan.tikratu.utils;

import android.content.Context;

/**
 * "Modulo activo" sin hooks sobre la propia app (con la API moderna el ambito es solo TikTok):
 * cuando TikTok, ya con el modulo cargado, lee los ajustes al arrancar, PrefsProvider anota la
 * hora. El modulo esta activo si eso ocurrio despues de instalar esta compilacion.
 */
public final class StatusChecker {
    private static final String PREFS = "tikratu_status";
    private static final String KEY_SEEN = "tiktok_loaded_at";

    private StatusChecker() {
    }

    /** Lo llama PrefsProvider cuando la consulta viene de TikTok. */
    public static void markLoadedByTikTok(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_SEEN, System.currentTimeMillis()).apply();
    }

    public static boolean isModuleActive(Context context) {
        long seen = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_SEEN, 0L);
        if (seen == 0L) return false;
        try {
            long installed = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
            return seen >= installed;
        } catch (Exception e) {
            return true;
        }
    }
}
