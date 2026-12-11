package com.medmaster.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/**
 * The daily study reminder. It is a real alarm on the phone, set by the reader, and it opens the
 * study timer when tapped. Turning it off cancels the alarm; nothing is scheduled behind their back.
 */
final class Reminder {

    static final String PREFS = "mye_reminder";
    static final String K_ON = "on";
    static final String K_HOUR = "hour";
    static final int DEFAULT_HOUR = 20;
    static final String CHANNEL = "mye_reminder";

    private Reminder() { }

    static boolean on(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(K_ON, false);
    }

    static int hour(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(K_HOUR, DEFAULT_HOUR);
    }

    static void set(Context c, boolean on, int hour) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(K_ON, on).putInt(K_HOUR, hour).apply();
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pending(c);
        if (am == null) return;
        am.cancel(pi);
        if (!on) return;
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY, pi);
    }

    private static PendingIntent pending(Context c) {
        Intent i = new Intent(c, ReminderReceiver.class);
        int flags = Build.VERSION.SDK_INT >= 23
                ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                : PendingIntent.FLAG_UPDATE_CURRENT;
        return PendingIntent.getBroadcast(c, 4101, i, flags);
    }

    /** posts the reminder; safe to call when the channel or permission is missing */
    static void show(Context c) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL,
                        S.t(c, "تنبيه المذاكرة", "Study reminder"), NotificationManager.IMPORTANCE_DEFAULT);
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(c, TimerActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = Build.VERSION.SDK_INT >= 23
                    ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                    : PendingIntent.FLAG_UPDATE_CURRENT;
            PendingIntent pi = PendingIntent.getActivity(c, 4102, open, flags);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CHANNEL)
                    : new Notification.Builder(c);
            b.setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(S.t(c, "وقت المذاكرة", "Study time"))
                    .setContentText(S.t(c, "25 دقيقة تركيز، وبعدها راحة.", "25 minutes of focus, then a break."))
                    .setContentIntent(pi)
                    .setAutoCancel(true);
            nm.notify(4103, b.build());
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Reminder.show: " + t);
        }
    }
}
