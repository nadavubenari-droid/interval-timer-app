package com.nadav.intervaltimer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After the app is updated, continue a workout that was running. */
public class UpdateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) return;
        if (!TimerService.restoreIfStopped(c)) return;
        try {
            c.startForegroundService(new Intent(c, TimerService.class).setAction(TimerService.A_RESTORE));
        } catch (Exception ignored) {
        }
    }
}
