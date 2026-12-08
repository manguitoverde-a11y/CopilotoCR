package com.copilotocr;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After a reboot or an app update: repair the reader if possible and restart the watchdog. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        KeepAlive.repair(context);
        KeepAlive.scheduleWatchdog(context);
    }
}
