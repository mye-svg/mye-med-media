package com.medmaster.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** fires the daily study reminder the reader set */
public class ReminderReceiver extends BroadcastReceiver {

    @Override public void onReceive(Context c, Intent i) {
        if (Reminder.on(c)) Reminder.show(c);
    }
}
