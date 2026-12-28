package dev.ryan.tikratu.streak;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Alarma de la renovación automática: despierta TikTok y programa la siguiente. */
public class StreakAutoReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!StreakAutoScheduler.ACTION_ALARM.equals(intent.getAction())) return;
        if (StreakAutoScheduler.enabled(context)) StreakAutoScheduler.wakeTikTok(context);
        StreakAutoScheduler.schedule(context);
    }
}
