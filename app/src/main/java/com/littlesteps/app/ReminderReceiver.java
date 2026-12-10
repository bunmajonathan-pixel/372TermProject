package com.littlesteps.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires when the next scheduled REMINDER is due (e.g. 7 PM "bring tomorrow", snack duty). */
public class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        ((LittleStepsApp) context.getApplicationContext()).deliver();
    }
}
