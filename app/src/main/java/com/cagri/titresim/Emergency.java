package com.cagri.titresim;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.telephony.SmsManager;

/**
 * Acil durum eşleşmesi. İki telefon birbirinin numarasını ve aynı ortak kodu kaydeder.
 * Düğmeye basan taraf "CT-ACIL kod" SMS'i yollar. Karşı telefon numarayı ve kodu doğrularsa
 * alarm sesiyle çalar, titrer ve tam ekran uyarı gösterir.
 */
final class Emergency {

    static final String KEY_BUDDY_NUM = "buddy_num";
    static final String KEY_BUDDY_CODE = "buddy_code";
    static final String KEY_BUDDY_NAME = "buddy_name";

    private static final String PREFIX = "CT-ACIL ";
    private static final String CHANNEL = "acil_v1";
    private static final int NOTIF_ID = 4242;
    private static final int SOS_PATTERN = 6; // Patterns.NAMES içindeki "SOS"

    private Emergency() {
    }

    /** Eşe acil durum SMS'i gönderir. SMS işletim sistemine teslim edilebildiyse true döner. */
    @SuppressWarnings("deprecation")
    static boolean send(Context c, SharedPreferences sp, PendingIntent sentResult) {
        String num = sp.getString(KEY_BUDDY_NUM, "");
        String code = sp.getString(KEY_BUDDY_CODE, "");
        if (num.isEmpty() || code.isEmpty()) return false;
        try {
            SmsManager sm = Build.VERSION.SDK_INT >= 31
                    ? c.getSystemService(SmsManager.class)
                    : SmsManager.getDefault();
            sm.sendTextMessage(num, null, PREFIX + code, sentResult, null);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Gelen SMS eşin acil durum mesajıysa alarmı başlatır ve true döner. */
    static boolean handleIncoming(Context c, SharedPreferences sp, String from, String body) {
        if (body == null || !body.startsWith(PREFIX)) return false;
        String num = sp.getString(KEY_BUDDY_NUM, "");
        String code = sp.getString(KEY_BUDDY_CODE, "");
        if (num.isEmpty() || code.isEmpty()) return false;
        if (!CallReceiver.last10(from).equals(CallReceiver.last10(num))) return false;
        if (!body.substring(PREFIX.length()).trim().equalsIgnoreCase(code)) return false;

        alert(c, sp.getString(KEY_BUDDY_NAME, ""));
        return true;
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
