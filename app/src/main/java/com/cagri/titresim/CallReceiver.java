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

    // Titreşim en fazla bu zamana kadar sürer (ms). Arama bitince zaten iptal edilir.
    private static long until = 0;

    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context context, Intent intent) {
        if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) return;

        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);

        if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            // Aynı arama için ikinci yayın gelirse tekrar başlatma
            if (System.currentTimeMillis() < until) return;

            SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (!sp.getBoolean(KEY_ON, true)) return;

            // Numara bazı yayınlarda boş gelir; doğru yayın gelince eşleşir
            String number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);

            if (sp.getBoolean(KEY_ALL, false) || matches(sp, number)) {
                if (vibrate(context, ringPattern())) {
                    until = System.currentTimeMillis() + 70000;
                }
            }
        } else {
            // Arama açıldı, reddedildi ya da kaçırıldı
            stop(context);
        }
    }

    private static long[] ringPattern() {
        int reps = 45;
        long[] p = new long[1 + reps * 2];
        p[0] = 0;
        for (int i = 0; i < reps; i++) {
            p[1 + i * 2] = 900;
            p[2 + i * 2] = 500;
        }
        return p;
    }

    private static boolean matches(SharedPreferences sp, String incoming) {
        String key = last10(incoming);
        if (key.isEmpty()) return false;
        Set<String> set = sp.getStringSet(KEY_LIST, null);
        if (set == null) return false;
        for (String e : set) {
            int cut = e.indexOf("::");
            if (cut < 0) continue;
            if (key.equals(last10(e.substring(cut + 2)))) return true;
        }
        return false;
    }

    // +90 532 123 45 67, 0532 123 45 67 ve 5321234567 aynı sayılır
    private static String last10(String s) {
        if (s == null) return "";
        String d = s.replaceAll("\\D", "");
        return d.length() > 10 ? d.substring(d.length() - 10) : d;
    }

    // Alarm olarak titreştiriyoruz: sessiz modu çoğunlukla aşar
    @SuppressWarnings("deprecation")
    static boolean vibrate(Context context, long[] pattern) {
        Vibrator v = (Vibrator) context.getApplicationContext().getSystemService(Context.VIBRATOR_SERVICE);
        if (v == null || !v.hasVibrator()) return false;
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        v.vibrate(VibrationEffect.createWaveform(pattern, -1), attrs);
        return true;
    }

    static void stop(Context context) {
        until = 0;
        Vibrator v = (Vibrator) context.getApplicationContext().getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null) v.cancel();
    }
}
