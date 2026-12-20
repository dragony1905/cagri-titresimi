package com.cagri.titresim;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.telephony.TelephonyManager;

import java.util.Set;

public class CallReceiver extends BroadcastReceiver {

    static final String PREFS = "ayar";
    static final String KEY_ON = "enabled";
    static final String KEY_ALL = "all";
    static final String KEY_LIST = "kisiler";
    /** Arama bittikten sonra titreşimin süreceği süre (ms). 0 = kapalı. */
    static final String KEY_AFTER = "after_ms";
    static final int DEFAULT_AFTER_MS = 60000;

    // Çalma sırasında bizim başlattığımız titreşimin durumu
    private static boolean active = false;     // titreşim başlatıldı
    private static boolean resolved = false;   // numara biliniyordu, kişiye göre desen seçildi
    private static boolean answered = false;   // arama açıldı
    private static int curPattern = 0;
    private static boolean curStrong = false;
    private static long until = 0;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) return;

        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            if (!sp.getBoolean(KEY_ON, true)) return;

            // Numara bazı yayınlarda boş gelir; numaralı yayın gelince kişiye göre desen seçilir
            String number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
            boolean hasNumber = number != null && !number.isEmpty();

            boolean live = active && System.currentTimeMillis() < until;
            if (live && (resolved || !hasNumber)) return;

            Entry e = find(sp, number);
            if (e == null && !sp.getBoolean(KEY_ALL, false)) return;

            int p = e != null ? e.pattern : 0;
            boolean s = e != null && e.strong;
            if (vibrate(context, Patterns.ring(p), s)) {
                active = true;
                resolved = hasNumber;
                answered = false;
                curPattern = p;
                curStrong = s;
                until = System.currentTimeMillis() + 70000;
            }

        } else if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
            // Arama açıldı: titreşim kesilir
            answered = true;
            cancelVibration(context);

        } else if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)) {
            boolean wasActive = active && System.currentTimeMillis() < until + 5000;
            boolean wasAnswered = answered;
            int p = curPattern;
            boolean s = curStrong;
            resetState();

            int after = sp.getInt(KEY_AFTER, DEFAULT_AFTER_MS);
            if (wasActive && !wasAnswered && after > 0) {
                // Arama cevaplanmadan bitti: seçilen süre kadar titremeye devam et
                vibrate(context, Patterns.timed(p, after), s);
            } else {
                cancelVibration(context);
            }
        }
    }

    /** Şu an bir arama için çalma titreşimi sürüyor mu? */
    static boolean isRinging() {
        return active && System.currentTimeMillis() < until;
    }

    static Entry find(SharedPreferences sp, String incoming) {
        String key = last10(incoming);
        if (key.isEmpty()) return null;
        Set<String> set = sp.getStringSet(KEY_LIST, null);
        if (set == null) return null;
        for (String raw : set) {
            Entry e = Entry.parse(raw);
            if (key.equals(last10(e.number))) return e;
        }
        return null;
    }

    // +90 532 123 45 67, 0532 123 45 67 ve 5321234567 aynı sayılır
    static String last10(String s) {
        if (s == null) return "";
        String d = s.replaceAll("\\D", "");
        return d.length() > 10 ? d.substring(d.length() - 10) : d;
    }

    // Alarm olarak titreştiriyoruz: sessiz modu çoğunlukla aşar
    static boolean vibrate(Context context, long[] pattern, boolean strong) {
        Vibrator v = (Vibrator) context.getApplicationContext().getSystemService(Context.VIBRATOR_SERVICE);
        if (v == null || !v.hasVibrator()) return false;
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        VibrationEffect fx = strong
                ? VibrationEffect.createWaveform(pattern, Patterns.amplitudes(pattern), -1)
                : VibrationEffect.createWaveform(pattern, -1);
        v.vibrate(fx, attrs);
        return true;
    }

    static boolean vibrate(Context context, long[] pattern) {
        return vibrate(context, pattern, false);
    }

    /** Ayar penceresinde seçilen deseni kısaca dener. */
    static void preview(Context context, int pattern, boolean strong) {
        vibrate(context, Patterns.preview(pattern), strong);
    }

    private static void resetState() {
        active = false;
        resolved = false;
        answered = false;
        until = 0;
    }

    private static void cancelVibration(Context context) {
        Vibrator v = (Vibrator) context.getApplicationContext().getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null) v.cancel();
    }

    /** Devam eden tüm titreşimi durdurur. */
    static void stop(Context context) {
        resetState();
        cancelVibration(context);
    }
}
