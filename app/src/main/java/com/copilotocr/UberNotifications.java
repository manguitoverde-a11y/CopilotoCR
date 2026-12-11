package com.copilotocr;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Optional: when Uber posts a notification (a new trip request while another app is in front), Copiloto
 * reads the screen at once. Only Uber's notifications are looked at, and only the fact that one arrived:
 * nothing from them is stored.
 */
public class UberNotifications extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !"com.ubercab.driver".equals(sbn.getPackageName())) return;
        OfferService s = OfferService.instance;
        if (s != null) s.onUberNotification();
    }
}
