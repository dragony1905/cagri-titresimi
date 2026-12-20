package com.cagri.titresim;

import java.util.regex.Matcher;

/**
 * Listedeki bir kişi: ad, numara, titreşim deseni ve şiddet.
 * Kayıt biçimi: "ad::numara::desen::şiddet". Eski "ad::numara" kayıtları da okunur.
 */
final class Entry {

    private static final java.util.regex.Pattern NEW_FORMAT =
            java.util.regex.Pattern.compile("^(.*)::([^:]*)::(\\d+)::([01])$");

    final String name;
    final String number;
    final int pattern;
    final boolean strong;

    Entry(String name, String number, int pattern, boolean strong) {
        this.name = name == null ? "" : name;
        this.number = number == null ? "" : number;
        this.pattern = Patterns.safe(pattern);
        this.strong = strong;
    }

    static Entry parse(String raw) {
        Matcher m = NEW_FORMAT.matcher(raw);
        if (m.matches()) {
            int pid;
            try {
                pid = Integer.parseInt(m.group(3));
            } catch (NumberFormatException ex) {
                pid = 0;
            }
            return new Entry(m.group(1), m.group(2), pid, "1".equals(m.group(4)));
        }
        int cut = raw.indexOf("::");
        if (cut < 0) return new Entry(raw, "", 0, false);
        return new Entry(raw.substring(0, cut), raw.substring(cut + 2), 0, false);
    }

    String serialize() {
        return name + "::" + number + "::" + pattern + "::" + (strong ? "1" : "0");
    }
}
