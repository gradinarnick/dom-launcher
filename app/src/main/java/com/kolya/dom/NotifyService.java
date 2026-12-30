package com.kolya.dom;

import android.app.Notification;
import android.content.Intent;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;

public class NotifyService extends NotificationListenerService {
    static NotifyService self;

    @Override public void onListenerConnected() { self = this; changed(); }
    @Override public void onListenerDisconnected() { self = null; }
    @Override public void onNotificationPosted(StatusBarNotification n) { changed(); }
    @Override public void onNotificationRemoved(StatusBarNotification n) { changed(); }

    private void changed() {
        sendBroadcast(new Intent("com.kolya.dom.BADGES").setPackage(getPackageName()));
        PanelService.refreshNotifications();
    }

    static List<StatusBarNotification> visible() {
        List<StatusBarNotification> out = new ArrayList<>();
        if (self == null) return out;
        try {
            for (StatusBarNotification n : self.getActiveNotifications())
                if ((n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) == 0) out.add(n);
        } catch (Exception ignored) { }
        out.sort((a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
        return out;
    }

    static int count(String pkg) {
        int c = 0;
        for (StatusBarNotification n : visible())
            if (n.getPackageName().equals(pkg) && n.isClearable()) c++;
        return c;
    }
}
