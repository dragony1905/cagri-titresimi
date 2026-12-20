package com.cagri.titresim;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;
import java.util.Set;

/** SMS ve mesaj uygulaması bildirimleri için ortak mantık. */
final class Messages {

    static final String KEY_MSG_ON = "msg_on";       // mesajlarda titret (ana anahtar)
    static final String KEY_SMS = "msg_sms";         // SMS dinlensin
    static final String KEY_MSG_ALL = "msg_all";     // listede olmayanlar da titretsin
    static final String KEY_APPS_OFF = "apps_off";   // kapatılan uygulamaların paket adları

    static final String[] APP_NAMES = {
            "WhatsApp", "WhatsApp Business", "Telegram", "Instagram", "Messenger", "Signal"
    };
    static final String[] APP_PKGS = {
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
            "com.instagram.android", "com.facebook.orca", "org.thoughtcrime.securesms"
    };

    private Messages() {
    }

    static boolean isSupportedApp(String pkg) {
        for (String p : APP_PKGS) {
            if (p.equals(pkg)) return true;
        }
        return false;
    }

    /** Bildirim başlığındaki ada göre listedeki kişiyi bulur. "Ali (3 mesaj)" gibi sayaçlar yok sayılır. */
    static Entry findByName(SharedPreferences sp, String title) {
        String t = norm(title);
        if (t.isEmpty()) return null;
        Set<String> set = sp.getStringSet(CallReceiver.KEY_LIST, null);
        if (set == null) return null;
        for (String raw : set) {
            Entry e = Entry.parse(raw);
            if (e.name.trim().isEmpty()) continue;
            if (t.equals(norm(e.name))) return e;
            // Bir kişiye birden fazla ad yazılabilir: "Ali; Ali Yılmaz; Abim"
            if (e.name.indexOf(';') >= 0) {
                for (String part : e.name.split(";")) {
                    if (!part.trim().isEmpty() && t.equals(norm(part))) return e;
                }
            }
        }
        return null;
    }

    private static String norm(String s) {
        if (s == null) return "";
        String x = s.replaceAll("\\s*\\(\\d+[^)]*\\)\\s*$", "").trim();
        return x.toLowerCase(Locale.forLanguageTag("tr-TR"));
    }

    /** Kişiye göre kısa titreşim verir. e boşsa "tüm mesajlar" modu açık olmalıdır. */
    static void fire(Context c, SharedPreferences sp, Entry e) {
        if (!sp.getBoolean(CallReceiver.KEY_ON, true)) return;
        if (!sp.getBoolean(KEY_MSG_ON, true)) return;
        if (e == null && !sp.getBoolean(KEY_MSG_ALL, false)) return;
        if (CallReceiver.isRinging()) return; // arama çalarken araya girme

        int p = e != null ? e.pattern : 0;
        boolean strong = e != null && e.strong;
        CallReceiver.vibrate(c, Patterns.message(p), strong);
    }
}
