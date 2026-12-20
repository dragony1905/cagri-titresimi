package com.cagri.titresim;

import android.app.Notification;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.Set;

/** WhatsApp, Telegram gibi uygulamaların bildirimlerini okuyup kişiye göre titreşim verir. */
public class MessageListener extends NotificationListenerService {

    private String lastSig = "";
    private long lastAt = 0;

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (!Messages.isSupportedApp(pkg)) return;

        Notification n = sbn.getNotification();
        if (n == null) return;
        // Grup özetlerini ve sürekli bildirimleri ("mesajlar kontrol ediliyor" gibi) atla
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;

        SharedPreferences sp = getSharedPreferences(CallReceiver.PREFS, MODE_PRIVATE);
        Set<String> off = sp.getStringSet(Messages.KEY_APPS_OFF, null);
        if (off != null && off.contains(pkg)) return;

        Bundle ex = n.extras;
        if (ex == null) return;
        CharSequence t = ex.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence tx = ex.getCharSequence(Notification.EXTRA_TEXT);
        String title = t == null ? "" : t.toString().trim();
        String text = tx == null ? "" : tx.toString().trim();
        if (title.isEmpty() || text.isEmpty()) return;

        // Uygulamalar aynı bildirimi birkaç kez güncelleyebilir: art arda aynısını yok say
        String sig = pkg + "|" + title + "|" + text;
        long now = System.currentTimeMillis();
        if (sig.equals(lastSig) && now - lastAt < 3000) return;
        lastSig = sig;
        lastAt = now;

        Messages.fire(this, sp, Messages.findByName(sp, title));
    }
}
