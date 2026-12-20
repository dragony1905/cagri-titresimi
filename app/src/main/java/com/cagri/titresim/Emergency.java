package com.cagri.titresim;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;

/**
 * Acil durum alarmı. Eşten gelen push mesajı (PushService) bu telefonda alarm sesi,
 * güçlü SOS titreşimi ve kilit ekranında tam ekran uyarı başlatır.
 */
final class Emergency {

    private static final String CHANNEL = "acil_v1";
    private static final int NOTIF_ID = 4242;
    private static final int SOS_PATTERN = 6; // Patterns.NAMES içindeki "SOS"

    private Emergency() {
    }

    /** Bu telefonda alarm sesi, titreşim ve tam ekran uyarı başlatır. */
    static void alert(Context c, String who) {
        Context ctx = c.getApplicationContext();
        String label = who == null || who.trim().isEmpty() ? "Eşin" : who.trim();

        // Alarm sesini sonuna kadar aç (sessiz mod alarmı kesmez)
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            am.setStreamVolume(AudioManager.STREAM_ALARM,
                    am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        } catch (Exception ignored) {
            // Rahatsız Etme izinleri ses ayarını engelleyebilir
        }

        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);

        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        NotificationChannel ch = new NotificationChannel(CHANNEL, "Acil durum",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Eşinden gelen acil durum bildirimi");
        ch.setSound(sound, attrs);
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 800, 400, 800, 400, 800});
        ch.setBypassDnd(true);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);

        Intent alertIntent = new Intent(ctx, AlertActivity.class)
                .putExtra("who", label)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open = PendingIntent.getActivity(ctx, 1, alertIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stopPi = PendingIntent.getBroadcast(ctx, 2,
                new Intent(ctx, StopReceiver.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Action stopAction = new Notification.Action.Builder(
                Icon.createWithResource(ctx, android.R.drawable.ic_menu_close_clear_cancel),
                "DURDUR", stopPi).build();

        Notification n = new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("ACİL DURUM")
                .setContentText(label + " acil yardım istiyor")
                .setCategory(Notification.CATEGORY_ALARM)
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .setAutoCancel(true)
                .setTimeoutAfter(5 * 60 * 1000)
                .addAction(stopAction)
                .build();
        n.flags |= Notification.FLAG_INSISTENT; // ses, bildirim kapatılana kadar tekrarlanır

        try {
            nm.notify(NOTIF_ID, n);
        } catch (Exception ignored) {
            // Bildirim izni verilmediyse yalnızca titreşim çalışır
        }

        // Güçlü SOS titreşimi (2 dakika)
        CallReceiver.vibrate(ctx, Patterns.timed(SOS_PATTERN, 120000), true);
    }

    /** Alarmı ve titreşimi durdurur. */
    static void stop(Context c) {
        Context ctx = c.getApplicationContext();
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancel(NOTIF_ID);
        CallReceiver.stop(ctx);
    }
}
