package com.cagri.titresim;

import java.util.ArrayList;
import java.util.List;

/** Titreşim desenleri. Her desen, "titre / dur" sürelerinden (ms) oluşan bir döngüdür. */
final class Patterns {

    static final String[] NAMES = {
            "Klasik",
            "Kısa kısa",
            "Uzun",
            "Çift vuruş",
            "Kalp atışı",
            "Hızlı titreşim",
            "SOS"
    };

    static final int COUNT = NAMES.length;

    // Her döngü "titre, dur, titre, dur..." diye başlar ve durma ile biter
    private static final long[][] CYCLES = {
            {900, 500},
            {200, 150, 200, 150, 200, 900},
            {2000, 700},
            {400, 150, 400, 900},
            {120, 100, 220, 900},
            {120, 80},
            {150, 150, 150, 150, 150, 400,
                    450, 150, 450, 150, 450, 400,
                    150, 150, 150, 150, 150, 1000}
    };

    private Patterns() {
    }

    static int safe(int id) {
        return id < 0 || id >= COUNT ? 0 : id;
    }

    /** Arama boyunca çalacak uzun desen (en fazla yaklaşık 65 saniye). */
    static long[] ring(int id) {
        return build(id, 65000, 400);
    }

    /** Mesaj geldiğinde verilecek kısa desen (yaklaşık 3,5 saniye). */
    static long[] message(int id) {
        return build(id, 3500, 80);
    }

    /** Arama bittikten sonra, verilen süre boyunca sürecek desen. */
    static long[] timed(int id, long ms) {
        return build(id, ms, 3000);
    }

    /** Ayar penceresinde denemek için kısa desen. */
    static long[] preview(int id) {
        return build(id, 2500, 40);
    }

    /** Titreşim süreleri için maksimum şiddet dizisi: "titre" aralıkları 255, "dur" aralıkları 0. */
    static int[] amplitudes(long[] timings) {
        int[] a = new int[timings.length];
        for (int i = 1; i < timings.length; i += 2) {
            a[i] = 255;
        }
        return a;
    }

    private static long[] build(int id, long maxMs, int maxEntries) {
        long[] cycle = CYCLES[safe(id)];
        List<Long> out = new ArrayList<>();
        out.add(0L); // başlangıçta bekleme yok
        long total = 0;
        do {
            for (long x : cycle) {
                out.add(x);
                total += x;
            }
        } while (total < maxMs && out.size() + cycle.length <= maxEntries);

        long[] arr = new long[out.size()];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = out.get(i);
        }
        return arr;
    }
}
