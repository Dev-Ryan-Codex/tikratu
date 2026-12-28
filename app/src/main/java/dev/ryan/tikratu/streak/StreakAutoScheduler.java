package dev.ryan.tikratu.streak;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

import dev.ryan.tikratu.utils.AppPrefs;
import dev.ryan.tikratu.utils.Prefs;

/**
 * Renovación automática de rachas sin abrir TikTok (como Tigrik dh3q.schedule/scheduleAt):
 * una alarma exacta a la hora elegida y despertares de respaldo cada hora durante las 4 horas
 * siguientes. Cada alarma despierta el proceso de TikTok en segundo plano con un broadcast
 * explícito a su NetworkReceiver (exportado); el módulo lo intercepta y hace la ronda.
 */
public final class StreakAutoScheduler {
    public static final String ACTION_WAKE = "dev.ryan.tikratu.STREAK_WAKE";
    static final String ACTION_ALARM = "dev.ryan.tikratu.STREAK_ALARM";
    private static final int CODE = 2001;
    private static final long HOUR = 60L * 60 * 1000;
    private static final int RETRIES = 4;

    private StreakAutoScheduler() {}

    static boolean enabled(Context c) {
        return AppPrefs.getBoolean(c, Prefs.KEY_STREAK_AUTO, false);
    }

    static int hour(Context c) {
        try {
            return Integer.parseInt(AppPrefs.getString(c, Prefs.KEY_STREAK_AUTO_HOUR, "20").trim());
        } catch (Throwable t) {
            return 20;
        }
    }

    private static PendingIntent pi(Context c) {
        Intent i = new Intent(c, StreakAutoReceiver.class).setAction(ACTION_ALARM);
        return PendingIntent.getBroadcast(c, CODE, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Programa la siguiente alarma (o la cancela si la opción está apagada). */
    public static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        if (!enabled(c)) {
            am.cancel(pi(c));
            return;
        }
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour(c));
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long start = cal.getTimeInMillis();
        long next;
        if (now < start) {
            next = start;
        } else if (now < start + RETRIES * HOUR) {
            next = now + HOUR;              // respaldo: otra ronda dentro de una hora
        } else {
            next = start + 24 * HOUR;       // mañana a la hora elegida
        }
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi(c));
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi(c));
    }

    /** Despierta el proceso de TikTok para que el módulo haga la ronda de rachas. */
    public static void wakeTikTok(Context c) {
        Intent i = new Intent(ACTION_WAKE);
        i.setComponent(new ComponentName("com.zhiliaoapp.musically", "com.ss.android.ugc.aweme.common.net.NetworkReceiver"));
        i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        c.sendBroadcast(i);
    }
}
