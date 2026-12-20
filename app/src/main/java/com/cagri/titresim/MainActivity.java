package com.cagri.titresim;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 100;
    private static final int REQ_PERM = 101;
    private static final int REQ_EMG = 102;
    private static final String ACTION_SMS_SENT = "com.cagri.titresim.SMS_SENT";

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

    private static final String[] AFTER_LABELS = {"Kapalı", "10 saniye", "30 saniye", "1 dakika", "5 dakika"};
    private static final int[] AFTER_MS = {0, 10000, 30000, 60000, 300000};

    private SharedPreferences sp;
    private LinearLayout listBox;
    private TextView permPill;
    private Button afterBtn;
    private TextView notifStatus;
    private TextView emgStatus;
    private Button emgSend;
    private BroadcastReceiver sentReceiver;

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
                "Açıksa listede olmayanlar da titretir (Klasik desen). Listedekiler kendi desenini kullanır.",
                CallReceiver.KEY_ALL, false);

        afterBtn = ghostButton("", v -> showAfterDialog());
        cardSettings.addView(afterBtn, buttonLp());
        TextView afterDesc = tv("Arama cevaplanmadan biterse (kaçan arama) titreşim bu süre boyunca sürer. "
                + "Aramayı sen açarsan hemen durur. Aramayı reddedersen de sürebilir.",
                13, COL_MUTED, false);
        afterDesc.setPadding(dp(2), dp(8), 0, 0);
        cardSettings.addView(afterDesc);
        updateAfterButton();

        // Kişiler kartı
        LinearLayout cardPeople = card(root);
        cardPeople.addView(sectionTitle("Titreşim verilecek kişiler"));
        TextView hint = tv("Kişiye dokunarak titreşim desenini ve şiddetini değiştirebilirsin.",
                12, COL_MUTED, false);
        hint.setPadding(0, 0, 0, dp(8));
        cardPeople.addView(hint);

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
        cardPeople.addView(ghostButton("Ad / numara yazarak ekle", v -> showPatternDialog(null)), buttonLp());

        // Acil durum kartı
        LinearLayout cardEmg = card(root);
        cardEmg.addView(sectionTitle("Acil durum eşi"));
        TextView emgHint = tv("İki kişi uygulamayı kurup birbirinin numarasını ve aynı kodu girince eşleşir. "
                + "Kırmızı düğmeye basınca eşinin telefonu, sessizde bile, hem çalar hem titrer. "
                + "SMS ile gider, internet gerekmez; operatörün SMS ücreti uygulanabilir. "
                + "Gerçek acil durumlarda 112'yi ara.", 12, COL_MUTED, false);
        emgHint.setPadding(0, 0, 0, dp(10));
        cardEmg.addView(emgHint);

        emgStatus = tv("", 14, COL_TEXT, true);
        emgStatus.setPadding(0, 0, 0, dp(6));
        cardEmg.addView(emgStatus);

        emgSend = dangerButton("🆘  ACİL DURUM", v -> confirmEmergency());
        cardEmg.addView(emgSend, buttonLp());
        cardEmg.addView(ghostButton("Eşleştir / düzenle", v -> showBuddyDialog()), buttonLp());
        cardEmg.addView(ghostButton("Acil durum izinlerini ver", v -> askEmergencyPermissions()), buttonLp());
        cardEmg.addView(ghostButton("Bu telefonda test et", v -> {
            Emergency.alert(this, "Test");
            startActivity(new Intent(this, AlertActivity.class).putExtra("who", "Test"));
        }), buttonLp());

        // Mesajlar kartı
        LinearLayout cardMsg = card(root);
        cardMsg.addView(sectionTitle("Mesajlar"));
        addSwitch(cardMsg, "Mesajlarda titret",
                "Listedeki kişiler yazınca kendi desenleriyle kısa titreşim verir.",
                Messages.KEY_MSG_ON, true);
        addSwitch(cardMsg, "SMS",
                "Kısa mesajları dinler. Gönderen numara listedeki kişiyle eşleşmeli.",
                Messages.KEY_SMS, true);
        addSwitch(cardMsg, "Tüm mesajlarda titret",
                "Açıksa listede olmayanlar da titretir (Klasik desen).",
                Messages.KEY_MSG_ALL, false);

        TextView appsTitle = sectionTitle("Mesaj uygulamaları");
        appsTitle.setPadding(0, dp(8), 0, dp(4));
        cardMsg.addView(appsTitle);
        for (int i = 0; i < Messages.APP_NAMES.length; i++) {
            addAppSwitch(cardMsg, Messages.APP_NAMES[i], Messages.APP_PKGS[i]);
        }

        notifStatus = tv("", 13, COL_MUTED, true);
        notifStatus.setPadding(0, dp(12), 0, 0);
        cardMsg.addView(notifStatus);
        cardMsg.addView(ghostButton("Bildirim erişimini aç", v -> {
            try {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } catch (Exception ex) {
                Toast.makeText(this, "Ayarlar açılamadı", Toast.LENGTH_SHORT).show();
            }
        }), buttonLp());
        cardMsg.addView(ghostButton("Ayar gri mi? Uygulama bilgisini aç", v -> {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + getPackageName()));
            startActivity(i);
        }), buttonLp());
        TextView msgNote = tv("Uygulama mesajları bildirimden okunur, bu yüzden bildirim erişimi gerekir. "
                + "Android 13 ve üstünde APK'yı dışarıdan kurduysan seçenek gri olabilir: "
                + "Uygulama bilgisi → sağ üstte ⋮ → \"Kısıtlanmış ayarlara izin ver\", sonra tekrar dene. "
                + "Eşleşme bildirimdeki ada göre yapılır, kişi adı rehberdekiyle aynı olmalı. "
                + "Grup mesajları eşleşmez.", 12, COL_MUTED, false);
        msgNote.setPadding(dp(2), dp(10), 0, 0);
        cardMsg.addView(msgNote);

        // Araçlar kartı
        LinearLayout cardTools = card(root);
        cardTools.addView(sectionTitle("Araçlar"));
        cardTools.addView(ghostButton("Test titreşimi", v -> {
            if (!CallReceiver.vibrate(this, new long[]{0, 700, 300, 700})) {
                Toast.makeText(this, "Bu cihazda titreşim motoru yok", Toast.LENGTH_SHORT).show();
            }
        }), buttonLp());
        cardTools.addView(ghostButton("Titreşimi durdur", v -> {
            CallReceiver.stop(this);
            Toast.makeText(this, "Titreşim durduruldu", Toast.LENGTH_SHORT).show();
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

        // SMS'in operatöre teslim edilip edilmediğini öğrenmek için
        sentReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (getResultCode() == Activity.RESULT_OK) {
                    Toast.makeText(MainActivity.this, "Acil durum SMS'i gönderildi", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(MainActivity.this,
                            "SMS gönderilemedi! Sinyali kontrol et. Gerekirse 112'yi ara.",
                            Toast.LENGTH_LONG).show();
                }
            }
        };
        IntentFilter sentFilter = new IntentFilter(ACTION_SMS_SENT);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(sentReceiver, sentFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(sentReceiver, sentFilter);
        }
        updateEmgStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermInfo();
        updateNotifStatus();
        updateEmgStatus();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        updatePermInfo();
        updateEmgStatus();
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

                // Aynı numara zaten varsa onu düzenle
                String key = CallReceiver.last10(num);
                String existingRaw = null;
                for (String raw : copy) {
                    if (CallReceiver.last10(Entry.parse(raw).number).equals(key)) {
                        existingRaw = raw;
                        break;
                    }
                }

                String rawToEdit;
                if (existingRaw == null) {
                    rawToEdit = new Entry(name == null ? "" : name.trim(), num.trim(), 0, false).serialize();
                    copy.add(rawToEdit);
                    sp.edit().putStringSet(CallReceiver.KEY_LIST, copy).apply();
                } else {
                    rawToEdit = existingRaw;
                }
                refreshList();
                showPatternDialog(rawToEdit);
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

        for (String raw : items) {
            Entry e = Entry.parse(raw);
            String shown = e.name.trim().isEmpty() ? e.number : e.name.trim().replace(";", " · ");

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF),
                    null, round(0xFFFFFFFF, 12)));
            row.setOnClickListener(v -> showPatternDialog(raw));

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

            // Ad, numara ve titreşim
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(12), 0, dp(8), 0);
            col.addView(tv(shown, 16, COL_TEXT, true));
            if (!e.name.trim().isEmpty() && !e.number.isEmpty()) {
                col.addView(tv(e.number, 13, COL_MUTED, false));
            }
            col.addView(tv("Titreşim: " + Patterns.NAMES[e.pattern] + (e.strong ? " · Güçlü" : ""),
                    12, COL_ACCENT2, false));
            row.addView(col, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            // Sil
            TextView del = tv("✕", 18, COL_MUTED, false);
            del.setPadding(dp(12), dp(8), dp(4), dp(8));
            del.setOnClickListener(v -> {
                Set<String> copy = new HashSet<>(items);
                copy.remove(raw);
                sp.edit().putStringSet(CallReceiver.KEY_LIST, copy).apply();
                refreshList();
            });
            row.addView(del);

            listBox.addView(row);
        }
    }

    // ---- Kişiye özel titreşim penceresi ----

    private void showPatternDialog(String raw) {
        Entry e = raw == null ? new Entry("", "", 0, false) : Entry.parse(raw);
        int[] chosen = {e.pattern};

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), 0);

        EditText nameEt = new EditText(this);
        // Kayıtlı ad "WhatsApp adı;Instagram adı" biçiminde tutulur
        String[] nameParts = e.name.split(";", 2);
        nameEt.setHint("WhatsApp / rehber adı");
        nameEt.setText(nameParts[0].trim());
        nameEt.setSingleLine(true);
        nameEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameEt.setTextColor(COL_TEXT);
        nameEt.setHintTextColor(COL_MUTED);
        box.addView(nameEt);

        EditText instaEt = new EditText(this);
        instaEt.setHint("Instagram adı (varsa)");
        instaEt.setText(nameParts.length > 1 ? nameParts[1].trim() : "");
        instaEt.setSingleLine(true);
        instaEt.setInputType(InputType.TYPE_CLASS_TEXT);
        instaEt.setTextColor(COL_TEXT);
        instaEt.setHintTextColor(COL_MUTED);
        box.addView(instaEt);

        EditText numEt = new EditText(this);
        numEt.setHint("Numara (arama ve SMS için)");
        numEt.setText(e.number);
        numEt.setSingleLine(true);
        numEt.setInputType(InputType.TYPE_CLASS_PHONE);
        numEt.setTextColor(COL_TEXT);
        numEt.setHintTextColor(COL_MUTED);
        box.addView(numEt);

        TextView nameHint = tv("Mesajlarda kişi, bildirimdeki adla eşleşir. WhatsApp'ta rehberdeki adı, "
                + "Instagram'da mesajda görünen adı ya da kullanıcı adını aynen yaz. "
                + "Arama ve SMS numarayla eşleşir; ad ya da numaradan biri boş olabilir.",
                12, COL_MUTED, false);
        nameHint.setPadding(0, dp(6), 0, dp(14));
        box.addView(nameHint);

        TextView hint = tv("Bir desen seçince titreşimi hemen deneyebilirsin.", 13, COL_MUTED, false);
        hint.setPadding(0, 0, 0, dp(8));
        box.addView(hint);

        RadioGroup group = new RadioGroup(this);
        for (int i = 0; i < Patterns.COUNT; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(1000 + i);
            rb.setText(Patterns.NAMES[i]);
            rb.setTextSize(16);
            rb.setPadding(dp(8), dp(10), 0, dp(10));
            group.addView(rb);
        }
        group.check(1000 + e.pattern);
        box.addView(group);

        CheckBox strong = new CheckBox(this);
        strong.setText("Güçlü titreşim (maksimum şiddet)");
        strong.setChecked(e.strong);
        box.addView(strong);

        // Dinleyiciler, ilk seçim yapıldıktan sonra bağlanır; pencere açılırken titremesin
        group.setOnCheckedChangeListener((g, id) -> {
            chosen[0] = id - 1000;
            CallReceiver.preview(this, chosen[0], strong.isChecked());
        });
        strong.setOnCheckedChangeListener((b, c) ->
                CallReceiver.preview(this, chosen[0], c));

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        String who = e.name.trim().isEmpty() ? e.number : e.name.trim().replace(";", " · ");
        new AlertDialog.Builder(this)
                .setTitle(raw == null ? "Yeni kişi" : who + " için titreşim")
                .setView(sv)
                .setPositiveButton("Kaydet", (d, w) -> {
                    String n1 = nameEt.getText().toString().replace("::", ":").replace(";", " ").trim();
                    String n2 = instaEt.getText().toString().replace("::", ":").replace(";", " ").trim();
                    String number = numEt.getText().toString().replace("::", ":").trim();
                    String name = n1.isEmpty() ? n2 : (n2.isEmpty() ? n1 : n1 + ";" + n2);
                    if (name.isEmpty() && number.isEmpty()) {
                        Toast.makeText(this, "Ad ya da numara yazmalısın", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Set<String> copy = new HashSet<>();
                    Set<String> saved = sp.getStringSet(CallReceiver.KEY_LIST, null);
                    if (saved != null) copy.addAll(saved);
                    if (raw != null) copy.remove(raw);
                    copy.add(new Entry(name, number, chosen[0], strong.isChecked()).serialize());
                    sp.edit().putStringSet(CallReceiver.KEY_LIST, copy).apply();
                    refreshList();
                })
                .setNegativeButton("İptal", null)
                .setOnDismissListener(dlg -> CallReceiver.stop(this))
                .show();
    }

    // ---- Arama bitince titreşim süresi ----

    private void updateAfterButton() {
        int cur = sp.getInt(CallReceiver.KEY_AFTER, CallReceiver.DEFAULT_AFTER_MS);
        String label = AFTER_LABELS[0];
        for (int i = 0; i < AFTER_MS.length; i++) {
            if (AFTER_MS[i] == cur) label = AFTER_LABELS[i];
        }
        afterBtn.setText("Arama bitince de titret: " + label);
    }

    private void showAfterDialog() {
        int cur = sp.getInt(CallReceiver.KEY_AFTER, CallReceiver.DEFAULT_AFTER_MS);
        int idx = 0;
        for (int i = 0; i < AFTER_MS.length; i++) {
            if (AFTER_MS[i] == cur) idx = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("Arama bitince titreşim")
                .setSingleChoiceItems(AFTER_LABELS, idx, (d, which) -> {
                    sp.edit().putInt(CallReceiver.KEY_AFTER, AFTER_MS[which]).apply();
                    updateAfterButton();
                    d.dismiss();
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    // ---- Acil durum eşi ----

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sentReceiver != null) {
            try {
                unregisterReceiver(sentReceiver);
            } catch (Exception ignored) {
                // zaten kayıtlı değil
            }
        }
    }

    private boolean isPaired() {
        return !sp.getString(Emergency.KEY_BUDDY_NUM, "").isEmpty()
                && !sp.getString(Emergency.KEY_BUDDY_CODE, "").isEmpty();
    }

    private String buddyLabel() {
        String n = sp.getString(Emergency.KEY_BUDDY_NAME, "").trim();
        return n.isEmpty() ? sp.getString(Emergency.KEY_BUDDY_NUM, "") : n;
    }

    private boolean hasEmergencyPerms() {
        boolean ok = checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
        if (Build.VERSION.SDK_INT >= 33) {
            ok = ok && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return ok;
    }

    private void askEmergencyPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.POST_NOTIFICATIONS}, REQ_EMG);
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.RECEIVE_SMS}, REQ_EMG);
        }
    }

    private void updateEmgStatus() {
        if (emgStatus == null) return;
        if (isPaired()) {
            String s = "●  Eşleşti: " + buddyLabel();
            if (hasEmergencyPerms()) {
                emgStatus.setTextColor(COL_OK);
            } else {
                s += "\n!  İzin eksik, \"Acil durum izinlerini ver\"e dokun";
                emgStatus.setTextColor(COL_WARN);
            }
            emgStatus.setText(s);
            emgSend.setVisibility(View.VISIBLE);
        } else {
            emgStatus.setText("Eşleşme yok. \"Eşleştir / düzenle\" ile başla.");
            emgStatus.setTextColor(COL_MUTED);
            emgSend.setVisibility(View.GONE);
        }
    }

    private void confirmEmergency() {
        if (!hasEmergencyPerms()) {
            askEmergencyPermissions();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Acil durum gönderilsin mi?")
                .setMessage(buddyLabel() + " kişisinin telefonu çalacak ve titreyecek.")
                .setPositiveButton("Gönder", (d, w) -> sendEmergency())
                .setNegativeButton("İptal", null)
                .show();
    }

    private void sendEmergency() {
        Intent si = new Intent(ACTION_SMS_SENT).setPackage(getPackageName());
        PendingIntent pi = PendingIntent.getBroadcast(this, 7, si,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (Emergency.send(this, sp, pi)) {
            Toast.makeText(this, "Gönderiliyor...", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "SMS gönderilemedi. Tekrar dene ya da 112'yi ara.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showBuddyDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), 0);

        EditText nameEt = styledField("Eşinin adı (isteğe bağlı)",
                sp.getString(Emergency.KEY_BUDDY_NAME, ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText numEt = styledField("Eşinin numarası (+90...)",
                sp.getString(Emergency.KEY_BUDDY_NUM, ""), InputType.TYPE_CLASS_PHONE);
        EditText codeEt = styledField("Ortak kod (iki telefonda aynı)",
                sp.getString(Emergency.KEY_BUDDY_CODE, ""), InputType.TYPE_CLASS_TEXT);
        box.addView(nameEt);
        box.addView(numEt);
        box.addView(codeEt);

        Button gen = ghostButton("Rastgele kod üret", v ->
                codeEt.setText(String.valueOf(100000 + new SecureRandom().nextInt(900000))));
        box.addView(gen, buttonLp());

        TextView info = tv("Eşin de senin numaranı yazıp aynı kodu girmeli. Kodu ona güvendiğin bir yoldan "
                + "(yüz yüze ya da arayarak) söyle. Kod, acil durum SMS'inin içinde gider; gelen kutusunda "
                + "görünür, o yüzden telefonunu başkasına açma.", 12, COL_MUTED, false);
        info.setPadding(0, dp(10), 0, dp(6));
        box.addView(info);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("Acil durum eşleşmesi")
                .setView(sv)
                .setPositiveButton("Kaydet", (d, w) -> {
                    String num = numEt.getText().toString().trim();
                    String code = codeEt.getText().toString().trim();
                    if (CallReceiver.last10(num).length() < 10) {
                        Toast.makeText(this, "Numara eksik görünüyor", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (code.length() < 4) {
                        Toast.makeText(this, "Kod en az 4 karakter olmalı", Toast.LENGTH_LONG).show();
                        return;
                    }
                    sp.edit()
                            .putString(Emergency.KEY_BUDDY_NAME, nameEt.getText().toString().trim())
                            .putString(Emergency.KEY_BUDDY_NUM, num)
                            .putString(Emergency.KEY_BUDDY_CODE, code)
                            .apply();
                    updateEmgStatus();
                    if (!hasEmergencyPerms()) askEmergencyPermissions();
                })
                .setNegativeButton("İptal", null);
        if (isPaired()) {
            b.setNeutralButton("Eşleşmeyi kaldır", (d, w) -> {
                sp.edit()
                        .remove(Emergency.KEY_BUDDY_NAME)
                        .remove(Emergency.KEY_BUDDY_NUM)
                        .remove(Emergency.KEY_BUDDY_CODE)
                        .apply();
                updateEmgStatus();
            });
        }
        b.show();
    }

    private EditText styledField(String hint, String value, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setSingleLine(true);
        et.setInputType(inputType);
        et.setTextColor(COL_TEXT);
        et.setHintTextColor(COL_MUTED);
        return et;
    }

    private Button dangerButton(String text, View.OnClickListener l) {
        Button b = styledButton(text, round(0xFFE11D48, 14), Color.WHITE, l);
        b.setTextSize(18);
        b.setMinHeight(dp(64));
        return b;
    }

    // ---- Mesaj uygulamaları ----

    private void addAppSwitch(LinearLayout parent, String name, String pkg) {
        Set<String> off = sp.getStringSet(Messages.KEY_APPS_OFF, null);
        Switch s = new Switch(this);
        s.setText(name);
        s.setTextColor(COL_TEXT);
        s.setTextSize(15);
        s.setChecked(off == null || !off.contains(pkg));
        s.setOnCheckedChangeListener((btn, checked) -> {
            Set<String> copy = new HashSet<>();
            Set<String> saved = sp.getStringSet(Messages.KEY_APPS_OFF, null);
            if (saved != null) copy.addAll(saved);
            if (checked) copy.remove(pkg);
            else copy.add(pkg);
            sp.edit().putStringSet(Messages.KEY_APPS_OFF, copy).apply();
        });
        s.setPadding(0, dp(8), 0, dp(8));
        parent.addView(s, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private boolean notifAccessEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return enabled != null && enabled.contains(getPackageName());
    }

    private void updateNotifStatus() {
        if (notifAccessEnabled()) {
            notifStatus.setText("●  Bildirim erişimi açık");
            notifStatus.setTextColor(COL_OK);
        } else {
            notifStatus.setText("!  Bildirim erişimi kapalı (uygulama mesajları için gerekli)");
            notifStatus.setTextColor(COL_WARN);
        }
    }

    // ---- İzinler ----

    private boolean hasPermissions() {
        return checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    private void askPermissions() {
        requestPermissions(new String[]{
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.RECEIVE_SMS}, REQ_PERM);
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
