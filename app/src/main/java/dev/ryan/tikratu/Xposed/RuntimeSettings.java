package dev.ryan.tikratu.Xposed;

import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import dev.ryan.tikratu.utils.log.ModuleLog;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Ajustes del modulo vistos desde el proceso de TikTok.
 *
 * Antes se consultaba el PrefsProvider cada 2 s por Binder (una IPC + un
 * Cursor + un HashMap nuevo cada vez, y ademas mantenia vivo el proceso de la
 * companion app). Ahora se lee una vez al arrancar y despues solo cuando la
 * companion app avisa con ContentResolver.notifyChange (ver AppPrefs.save).
 * Si no se puede registrar el observer, se cae a un sondeo lento de 30 s.
 */
public final class RuntimeSettings {
    private static final Uri URI_ALL = Uri.parse("content://dev.ryan.tikratu.prefs/all");
    private static final long FALLBACK_POLL_MS = 30_000L;

    private static Context appContext;
    private static Handler handler;
    private static volatile Map<String, String> cache = Collections.emptyMap();
    /** Sube en cada recarga: permite a los hooks cachear valores derivados. */
    private static volatile int generation;

    private RuntimeSettings() {
    }

    public static synchronized void init(Context context) {
        if (appContext != null) {
            return;
        }
        Context app = context.getApplicationContext();
        appContext = app != null ? app : context;
        load();
        HandlerThread thread = new HandlerThread("TikRatu-settings");
        thread.setDaemon(true);
        thread.start();
        handler = new Handler(thread.getLooper());
        try {
            appContext.getContentResolver().registerContentObserver(URI_ALL, true, new ContentObserver(handler) {
                @Override
                public void onChange(boolean selfChange) {
                    // Varios cambios seguidos (p. ej. elegir fuente = 2 escrituras) se agrupan.
                    handler.removeCallbacks(RELOAD);
                    handler.postDelayed(RELOAD, 150);
                }
            });
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | RuntimeSettings): sin observer (" + t + "), sondeo cada 30 s");
            handler.postDelayed(POLL, FALLBACK_POLL_MS);
        }
    }

    private static final Runnable RELOAD = RuntimeSettings::load;

    private static final Runnable POLL = new Runnable() {
        @Override
        public void run() {
            load();
            handler.postDelayed(this, FALLBACK_POLL_MS);
        }
    };

    private static void load() {
        try (Cursor cursor = appContext.getContentResolver().query(URI_ALL, null, null, null, null)) {
            if (cursor == null) {
                return;
            }
            Map<String, String> fresh = new HashMap<>(Math.max(16, cursor.getCount() * 2));
            int keyIdx = cursor.getColumnIndexOrThrow("key");
            int valueIdx = cursor.getColumnIndexOrThrow("value");
            while (cursor.moveToNext()) {
                fresh.put(cursor.getString(keyIdx), cursor.getString(valueIdx));
            }
            if (!fresh.equals(cache)) {
                cache = fresh;
                generation++;
            }
        } catch (Throwable t) {
            ModuleLog.line("(TikRatu | RuntimeSettings): fallo el refresh (" + t + ")");
        }
    }

    public static Context context() {
        return appContext;
    }

    public static int generation() {
        return generation;
    }

    public static boolean enabled(String key, boolean defaultValue) {
        String v = cache.get(key);
        return v != null ? "true".equalsIgnoreCase(v) : defaultValue;
    }

    public static long getLong(String key, long defaultValue) {
        String v = cache.get(key);
        if (v == null) {
            return defaultValue;
        }
        try {
            return Long.parseLong(v.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static String getString(String key, String defaultValue) {
        String v = cache.get(key);
        return v != null ? v : defaultValue;
    }
}
