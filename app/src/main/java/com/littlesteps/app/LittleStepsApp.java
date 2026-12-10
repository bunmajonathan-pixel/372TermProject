package com.littlesteps.app;

import android.app.AlarmManager;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import com.littlesteps.core.api.ApiRouter;
import com.littlesteps.core.data.Row;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Holds the one ApiRouter (service + data layers) for the process, and turns the service
 * layer's notification outbox and scheduled reminders into Android notifications and alarms.
 */
public class LittleStepsApp extends Application {
    static final String CHANNEL = "littlesteps";
    private static ApiRouter router;
    private int nextId = 100;

    public static synchronized ApiRouter router(Context c) {
        if (router == null) router = new ApiRouter(new AndroidDb(c.getApplicationContext()));
        return router;
    }

    @Override public void onCreate() {
        super.onCreate();
        NotificationChannel ch = new NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Check-ins, Whoops Reports, medication, pick-up and reminders");
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    /** Shows pending notifications (one per message, even if both parents receive it) and re-arms the reminder alarm. */
    public synchronized void deliver() {
        ApiRouter api = router(this);
        List<Row> pending = api.drainNotifications();
        boolean allowed = Build.VERSION.SDK_INT < 33 || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        NotificationManager nm = getSystemService(NotificationManager.class);
        Set<String> seen = new HashSet<>();
        for (Row n : pending) {
            if (n.str("suppressed_reason") != null) continue;
            String key = n.str("recipient_role") + "|" + n.str("title") + "|" + n.str("body");
            if (!seen.add(key) || !allowed) continue;
            Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification note = new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notify)
                    .setContentTitle(n.str("title"))
                    .setContentText(n.str("body"))
                    .setStyle(new Notification.BigTextStyle().bigText(n.str("body")))
                    .setSubText("To " + n.str("recipient_role").toLowerCase(java.util.Locale.ROOT) + (n.bool("is_safety") ? " · safety" : ""))
                    .setColor(0xFF2E7D6B)
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build();
            nm.notify(nextId++, note);
        }
        scheduleNextReminder(api);
    }

    private void scheduleNextReminder(ApiRouter api) {
        AlarmManager am = getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(this, 1, new Intent(this, ReminderReceiver.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        List<Row> scheduled = api.scheduledReminders();
        if (scheduled.isEmpty()) return;
        // Reminder times are on the demo clock; convert back to the device clock.
        LocalDateTime when = LocalDateTime.parse(scheduled.get(0).str("scheduled_for")).minusDays(api.clock().getOffsetDays());
        long at = Math.max(System.currentTimeMillis() + 5_000, when.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
        am.set(AlarmManager.RTC_WAKEUP, at, pi);
    }
}
