package com.cagri.titresim;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 100;
    private static final int REQ_PERM = 101;

    private static final int COL_BG = 0xFF0F1226;
    private static final int COL_CARD = 0xFF1A1F3D;
    private static final int COL_TEXT = 0xFFF2F4FF;
    private static final int COL_MUTED = 0xFF9AA3C7;
    private static final int COL_ACCENT = 0xFF7C5CFF;
    private static final int COL_ACCENT2 = 0xFF22D3EE;
    private static final int COL_OK = 0xFF34D399;
    private static final int COL_WARN = 0xFFFBBF24;
    private static final int COL_LINE = 0xFF39406B;
    private static final int[] AVATAR_COLORS = {
            0xFF7C5CFF, 0xFF22D3EE, 0xFFF472B6, 0xFFFBBF24, 0xFF34D399, 0xFFFB923C
    };

    private SharedPreferences sp;
    private LinearLayout listBox;
    private TextView permPill;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences(CallReceiver.PREFS, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(32), dp(20), dp(32));
        scroll.addView(root);

        // Başlık
        root.addView(tv("📳", 40, COL_TEXT, false));
        root.addView(tv("Çağrı Titreşimi", 28, COL_TEXT, true));

        TextView sub = tv("Seçtiğin kişiler aradığında telefon, sessiz modda bile titresin.",
                14, COL_MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(16));
        root.addView(sub);

        // İzin durumu etiketi
        permPill = tv("", 13, COL_TEXT, true);
        permPill.setPadding(dp(14), dp(8), dp(14), dp(8));
        permPill.setOnClickListener(v -> {
            if (!hasPermissions()) askPermissions();
        });
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pillLp.bottomMargin = dp(16);
        root.addView(permPill, pillLp);

        // Ayarlar kartı
        LinearLayout cardSettings = card(root);
        cardSettings.addView(sectionTitle("Ayarlar"));
        addSwitch(cardSettings, "Uygulama açık",
                "Kapatırsan hiçbir aramada titreşim vermez.",
                CallReceiver.KEY_ON, true);
        addSwitch(cardSettings, "Tüm aramalarda titret",
                "Açıksa kişi listesi yok sayılır, herkes için titrer.",
                CallReceiver.KEY_ALL, false);

        // Kişiler kartı
        LinearLayout cardPeople = card(root);
        cardPeople.addView(sectionTitle("Titreşim verilecek kişiler"));
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        cardPeople.addView(listBox);

        Button add = primaryButton("＋  Kişi ekle", v -> {
            Intent pick = new Intent(Intent.ACTION_PICK,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
            startActivityForResult(pick, REQ_PICK);
        });
        LinearLayout.LayoutParams addLp = buttonLp();
        addLp.topMargin = dp(14);
        cardPeople.addView(add, addLp);

        // Araçlar kartı
        LinearLayout cardTools = card(root);
        cardTools.addView(sectionTitle("Araçlar"));
        cardTools.addView(ghostButton("Test titreşimi", v -> {
            if (!CallReceiver.vibrate(this, new long[]{0, 700, 300, 700})) {
                Toast.makeText(this, "Bu cihazda titreşim motoru yok", Toast.LENGTH_SHORT).show();
            }
        }), buttonLp());
        cardTools.addView(ghostButton("Pil kısıtlamasını kaldır", v ->
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))),
                buttonLp());

        // Alt not
        TextView note = tv("Titreşim alarm olarak verilir, bu yüzden sessiz modda da çalışması beklenir. "
                + "Bazı telefonlarda (Xiaomi, Huawei, Samsung vb.) uygulamayı pil kısıtlamasından "
                + "muaf tutman ve otomatik başlatmaya izin vermen gerekebilir. "
                + "Kişi bazlı mod için izinler şart, çünkü arayan numarayı görmek için "
                + "arama kaydı izni gerekir.", 12, COL_MUTED, false);
        note.setPadding(dp(4), dp(4), dp(4), 0);
        root.addView(note);

        setContentView(scroll);
        refreshList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermInfo();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        updatePermInfo();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        String[] cols = {
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
        };
        try (Cursor c = getContentResolver().query(data.getData(), cols, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String num = c.getString(0);
                String name = c.getString(1);
                if (num == null || num.trim().isEmpty()) return;

                Set<String> copy = new HashSet<>();
                Set<String> saved = sp.getStringSet(CallReceiver.KEY_LIST, null);
                if (saved != null) copy.addAll(saved);
                copy.add((name == null ? "" : name) + "::" + num.trim());
                sp.edit().putStringSet(CallReceiver.KEY_LIST, copy).apply();
                refreshList();
            }
        }
    }

    // ---- Liste ----

    private void refreshList() {
        listBox.removeAllViews();

        Set<String> saved = sp.getStringSet(CallReceiver.KEY_LIST, null);
        List<String> items = new ArrayList<>();
        if (saved != null) items.addAll(saved);
        Collections.sort(items);

        if (items.isEmpty()) {
            TextView empty = tv("Henüz kişi eklenmedi.\nAşağıdan rehberden seçebilirsin.",
                    14, COL_MUTED, false);
            empty.setPadding(0, dp(4), 0, dp(4));
            listBox.addView(empty);
            return;
        }

        for (String entry : items) {
            int cut = entry.indexOf("::");
            String name = cut >= 0 ? entry.substring(0, cut).trim() : entry;
            String num = cut >= 0 ? entry.substring(cut + 2) : "";
            String shown = name.isEmpty() ? num : name;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));

            // Avatar
            String initial = shown.isEmpty() ? "#"
                    : shown.substring(0, 1).toUpperCase(Locale.forLanguageTag("tr-TR"));
            int color = AVATAR_COLORS[(shown.hashCode() & 0x7fffffff) % AVATAR_COLORS.length];
            TextView avatar = tv(initial, 18, Color.WHITE, true);
            avatar.setGravity(Gravity.CENTER);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(color);
            avatar.setBackground(circle);
            row.addView(avatar, new LinearLayout.LayoutParams(dp(44), dp(44)));

            // Ad ve numara
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(12), 0, dp(8), 0);
            col.addView(tv(shown, 16, COL_TEXT, true));
            if (!name.isEmpty() && !num.isEmpty()) {
                col.addView(tv(num, 13, COL_MUTED, false));
            }
            row.addView(col, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            // Sil
            TextView del = tv("✕", 18, COL_MUTED, false);
            del.setPadding(dp(12), dp(8), dp(4), dp(8));
            del.setOnClickListener(v -> {
                Set<String> copy = new HashSet<>(items);
                copy.remove(entry);
                sp.edit().putStringSet(CallReceiver.KEY_LIST, copy).apply();
                refreshList();
            });
            row.addView(del);

            listBox.addView(row);
        }
    }

    // ---- İzinler ----

    private boolean hasPermissions() {
        return checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED;
    }

    private void askPermissions() {
        requestPermissions(new String[]{
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG}, REQ_PERM);
    }

    private void updatePermInfo() {
        if (hasPermissions()) {
            permPill.setText("●  İzinler tamam");
            permPill.setTextColor(COL_OK);
            permPill.setBackground(round(0x2234D399, 20));
        } else {
            permPill.setText("!  İzin gerekli, dokun");
            permPill.setTextColor(COL_WARN);
            permPill.setBackground(round(0x22FBBF24, 20));
        }
    }

    // ---- Görünüm yardımcıları ----

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(16), dp(18), dp(18));
        c.setBackground(round(COL_CARD, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        parent.addView(c, lp);
        return c;
    }

    private TextView sectionTitle(String text) {
        TextView t = tv(text, 13, COL_MUTED, true);
        t.setPadding(0, 0, 0, dp(10));
        return t;
    }

    private void addSwitch(LinearLayout parent, String title, String desc, String key, boolean def) {
        Switch s = new Switch(this);
        s.setText(title);
        s.setTextColor(COL_TEXT);
        s.setTextSize(16);
        s.setChecked(sp.getBoolean(key, def));
        s.setOnCheckedChangeListener((btn, checked) ->
                sp.edit().putBoolean(key, checked).apply());
        s.setPadding(0, dp(6), 0, 0);
        parent.addView(s, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView d = tv(desc, 13, COL_MUTED, false);
        d.setPadding(0, dp(2), 0, dp(10));
        parent.addView(d);
    }

    private Button primaryButton(String text, View.OnClickListener l) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{COL_ACCENT, COL_ACCENT2});
        g.setCornerRadius(dp(14));
        return styledButton(text, g, Color.WHITE, l);
    }

    private Button ghostButton(String text, View.OnClickListener l) {
        GradientDrawable g = round(0x00000000, 14);
        g.setStroke(dp(1), COL_LINE);
        return styledButton(text, g, COL_TEXT, l);
    }

    private Button styledButton(String text, GradientDrawable bg, int textColor, View.OnClickListener l) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(textColor);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(dp(52));
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg, null));
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams buttonLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        return lp;
    }

    private TextView tv(String text, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
