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
import android.os.Handler;
import android.os.Looper;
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

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;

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
    private Button btnCreate;
    private Button btnJoin;
    private Button btnUnpair;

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
        TextView emgHint = tv("İki kişi uygulamayı kurup bir kodla eşleşir. Kırmızı düğmeye basınca eşinin "
                + "telefonu, sessizde bile, hem çalar hem titrer ve kilit ekranında uyarı açılır. "
                + "İki telefonda da internet gerekir. Gerçek acil durumlarda 112'yi ara.", 12, COL_MUTED, false);
        emgHint.setPadding(0, 0, 0, dp(10));
        cardEmg.addView(emgHint);

        emgStatus = tv("", 14, COL_TEXT, true);
        emgStatus.setPadding(0, 0, 0, dp(6));
        cardEmg.addView(emgStatus);

        emgSend = dangerButton("🆘  ACİL DURUM", v -> confirmEmergency());
        cardEmg.addView(emgSend, buttonLp());
        btnCreate = primaryButton("Eşleşme kodu oluştur", v -> createCode());
        cardEmg.addView(btnCreate, buttonLp());
        btnJoin = ghostButton("Eşinin kodunu gir", v -> joinCode());
        cardEmg.addView(btnJoin, buttonLp());
        cardEmg.addView(ghostButton("Adımı değiştir", v -> showNameDialog(null)), buttonLp());
        cardEmg.addView(ghostButton("Bildirim iznini ver", v -> askEmergencyPermissions()), buttonLp());
        cardEmg.addView(ghostButton("Sunucu üzerinden kendime test gönder", v ->
                registered(() -> sendAlert(true))), buttonLp());
        cardEmg.addView(ghostButton("Alarmı burada dene (internetsiz)", v -> {
            Emergency.alert(this, "Test");
            startActivity(new Intent(this, AlertActivity.class).putExtra("who", "Test"));
        }), buttonLp());
        btnUnpair = ghostButton("Eşleşmeyi kaldır", v -> confirmUnpair());
        cardEmg.addView(btnUnpair, buttonLp());

        // Mesajlar kartı (yalnızca tam sürüm)
        if (BuildConfig.FULL) {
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
        cardMsg.addView(primaryButton("Son mesaj bildirimlerini gör", v -> showRecentDialog()), buttonLp());
        TextView msgNote = tv("Uygulama mesajları bildirimden okunur, bu yüzden bildirim erişimi gerekir. "
                + "Android 13 ve üstünde APK'yı dışarıdan kurduysan seçenek gri olabilir: "
                + "Uygulama bilgisi → sağ üstte ⋮ → \"Kısıtlanmış ayarlara izin ver\", sonra tekrar dene. "
                + "Eşleşme bildirimdeki ada göre yapılır, kişi adı rehberdekiyle aynı olmalı. "
                + "Grup mesajları eşleşmez.", 12, COL_MUTED, false);
        msgNote.setPadding(dp(2), dp(10), 0, 0);
        cardMsg.addView(msgNote);
        }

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

        // Bu telefonu sunucuya kaydet (push anahtarıyla), sonra eşleşme durumunu al
        Server.ensureIdentity(sp);
        updateEmgStatus();
        PushService.registerDevice(this, r -> refreshPairStatus());
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermInfo();
        updateNotifStatus();
        updateEmgStatus();
        refreshPairStatus();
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

    // ---- Acil durum eşi (Lovable sunucusu + Firebase push) ----

    private boolean isPaired() {
        return sp.getBoolean(Server.KEY_PAIRED, false);
    }

    private String partnerLabel() {
        String n = sp.getString(Server.KEY_PARTNER, "").trim();
        return n.isEmpty() ? "Eşin" : n;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private boolean hasEmergencyPerms() {
        if (Build.VERSION.SDK_INT >= 33) {
            return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private void askEmergencyPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_EMG);
        } else {
            toast("Bu Android sürümünde ek izin gerekmiyor.");
        }
    }

    private void updateEmgStatus() {
        if (emgStatus == null) return;
        boolean paired = isPaired();
        String s;
        int color;
        if (!Server.configured()) {
            s = "!  Sunucu adresi ayarlanmamış";
            color = COL_WARN;
        } else if (paired) {
            s = "●  Eşleşti: " + partnerLabel();
            color = COL_OK;
        } else {
            s = "Eşleşme yok. Kod oluştur ya da eşinin kodunu gir.";
            color = COL_MUTED;
        }
        if (!PushService.firebaseReady(this)) {
            s += "\n!  Bildirim servisi (Firebase) henüz ayarlı değil";
            color = COL_WARN;
        }
        if (!hasEmergencyPerms()) {
            s += "\n!  Bildirim izni eksik, \"Bildirim iznini ver\"e dokun";
            color = COL_WARN;
        }
        String me = sp.getString(Server.KEY_MY_NAME, "").trim();
        s += "\nAdın: " + (me.isEmpty() ? "(henüz yok)" : me);
        emgStatus.setText(s);
        emgStatus.setTextColor(color);

        emgSend.setVisibility(paired ? View.VISIBLE : View.GONE);
        btnUnpair.setVisibility(paired ? View.VISIBLE : View.GONE);
        btnCreate.setVisibility(paired ? View.GONE : View.VISIBLE);
        btnJoin.setVisibility(paired ? View.GONE : View.VISIBLE);
    }

    /** Eşleşme durumunu sunucudan alır (eşin eşleşmeyi kaldırmış olabilir). */
    private void refreshPairStatus() {
        if (!Server.configured()) return;
        Server.call("status", Server.auth(sp), r -> {
            if (!r.optBoolean("ok")) return;
            boolean paired = r.optBoolean("paired", false);
            String pn = r.isNull("partner_name") ? "" : r.optString("partner_name", "");
            sp.edit().putBoolean(Server.KEY_PAIRED, paired).putString(Server.KEY_PARTNER, pn).apply();
            updateEmgStatus();
        });
    }

    /** Ad yoksa önce sorar; sonra cihazı sunucuya kaydedip işi yapar. */
    private void withName(Runnable action) {
        if (sp.getString(Server.KEY_MY_NAME, "").trim().isEmpty()) {
            showNameDialog(action);
        } else {
            registered(action);
        }
    }

    /** Cihazı (push anahtarıyla) sunucuya kaydeder, başarılıysa işi yapar. */
    private void registered(Runnable action) {
        PushService.registerDevice(this, r -> {
            if (r.optBoolean("ok")) {
                action.run();
            } else {
                toast(Server.errorText(r));
            }
        });
    }

    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        return box;
    }

    private void showNameDialog(Runnable after) {
        LinearLayout box = dialogBox();
        EditText et = styledField("Adın (eşin bunu görecek)", sp.getString(Server.KEY_MY_NAME, ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        box.addView(et);
        new AlertDialog.Builder(this)
                .setTitle("Adın")
                .setView(box)
                .setPositiveButton("Kaydet", (d, w) -> {
                    String n = et.getText().toString().trim();
                    if (n.length() > 40) n = n.substring(0, 40);
                    if (n.isEmpty()) {
                        toast("Bir ad yazmalısın");
                        return;
                    }
                    sp.edit().putString(Server.KEY_MY_NAME, n).apply();
                    updateEmgStatus();
                    registered(after != null ? after : () -> toast("Adın kaydedildi"));
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void createCode() {
        withName(() -> Server.call("pair-create", Server.auth(sp), r -> {
            if (!r.optBoolean("ok")) {
                toast(Server.errorText(r));
                return;
            }
            showCodeDialog(r.optString("code", ""));
        }));
    }

    private void showCodeDialog(String code) {
        LinearLayout box = dialogBox();
        TextView big = tv(code, 44, COL_TEXT, true);
        big.setGravity(Gravity.CENTER);
        big.setLetterSpacing(0.15f);
        big.setPadding(0, dp(8), 0, dp(8));
        box.addView(big);
        TextView info = tv("Bu kodu eşine söyle. O, kendi telefonunda \"Eşinin kodunu gir\"e dokunup "
                + "bu kodu yazsın. Kod 10 dakika geçerli. Eşin girince bu pencere kendiliğinden kapanır.",
                13, COL_MUTED, false);
        info.setPadding(0, 0, 0, dp(8));
        box.addView(info);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Eşleşme kodun")
                .setView(box)
                .setNegativeButton("Kapat", null)
                .create();

        // Eşin kodu girince otomatik anla (3 saniyede bir sor)
        Handler h = new Handler(Looper.getMainLooper());
        long end = System.currentTimeMillis() + 10 * 60 * 1000;
        Runnable[] poll = new Runnable[1];
        poll[0] = () -> {
            if (!dlg.isShowing() || System.currentTimeMillis() > end) return;
            Server.call("status", Server.auth(sp), r -> {
                if (r.optBoolean("ok") && r.optBoolean("paired")) {
                    String pn = r.isNull("partner_name") ? "" : r.optString("partner_name", "");
                    sp.edit().putBoolean(Server.KEY_PAIRED, true).putString(Server.KEY_PARTNER, pn).apply();
                    updateEmgStatus();
                    if (dlg.isShowing()) dlg.dismiss();
                    toast("Eşleşti: " + partnerLabel());
                } else {
                    h.postDelayed(poll[0], 3000);
                }
            });
        };
        dlg.setOnShowListener(d -> h.postDelayed(poll[0], 3000));
        dlg.show();
    }

    private void joinCode() {
        LinearLayout box = dialogBox();
        EditText et = styledField("6 haneli kod", "", InputType.TYPE_CLASS_NUMBER);
        box.addView(et);
        new AlertDialog.Builder(this)
                .setTitle("Eşinin kodunu gir")
                .setView(box)
                .setPositiveButton("Eşleş", (d, w) -> {
                    String code = et.getText().toString().trim();
                    if (!code.matches("\\d{6}")) {
                        toast("Kod 6 haneli olmalı");
                        return;
                    }
                    withName(() -> Server.call("pair-join", Server.with(Server.auth(sp), "code", code), r -> {
                        if (!r.optBoolean("ok")) {
                            toast(Server.errorText(r));
                            return;
                        }
                        sp.edit()
                                .putBoolean(Server.KEY_PAIRED, true)
                                .putString(Server.KEY_PARTNER, r.optString("partner_name", ""))
                                .apply();
                        updateEmgStatus();
                        toast("Eşleşti: " + partnerLabel());
                    }));
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void confirmUnpair() {
        new AlertDialog.Builder(this)
                .setTitle("Eşleşme kaldırılsın mı?")
                .setMessage(partnerLabel() + " ile eşleşmen iki tarafta da kaldırılacak.")
                .setPositiveButton("Kaldır", (d, w) -> Server.call("unpair", Server.auth(sp), r -> {
                    if (!r.optBoolean("ok")) {
                        toast(Server.errorText(r));
                        return;
                    }
                    sp.edit().putBoolean(Server.KEY_PAIRED, false).remove(Server.KEY_PARTNER).apply();
                    updateEmgStatus();
                    toast("Eşleşme kaldırıldı");
                }))
                .setNegativeButton("İptal", null)
                .show();
    }

    private void confirmEmergency() {
        new AlertDialog.Builder(this)
                .setTitle("Acil durum gönderilsin mi?")
                .setMessage(partnerLabel() + " kişisinin telefonu çalacak ve titreyecek.")
                .setPositiveButton("Gönder", (d, w) -> sendAlert(false))
                .setNegativeButton("İptal", null)
                .show();
    }

    private void sendAlert(boolean test) {
        Toast.makeText(this, test ? "Test gönderiliyor..." : "Gönderiliyor...", Toast.LENGTH_SHORT).show();
        JSONObject body = Server.auth(sp);
        if (test) Server.with(body, "test", true);
        Server.call("alert", body, r -> {
            if (r.optBoolean("ok")) {
                toast(test ? "Test gönderildi. Birkaç saniye içinde bu telefon çalmalı."
                        : "Acil durum gönderildi");
            } else {
                toast(Server.errorText(r));
            }
        });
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

    // ---- Son mesaj bildirimleri (hangi adla geldiğini görmek için) ----

    private void showRecentDialog() {
        JSONArray arr = Messages.recent(sp);
        if (arr.length() == 0) {
            toast("Henüz mesaj bildirimi yok. Bildirim erişimini aç, sonra birine sana mesaj attır "
                    + "ve buraya tekrar bak.");
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR"));
        String[] labels = new String[arr.length()];
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                labels[i] = "?";
                continue;
            }
            JSONArray names = o.optJSONArray("names");
            StringBuilder ns = new StringBuilder();
            for (int j = 0; names != null && j < names.length(); j++) {
                if (j > 0) ns.append("  /  ");
                ns.append(names.optString(j));
            }
            String match = o.optString("match", "");
            labels[i] = o.optString("app") + " · " + fmt.format(new Date(o.optLong("t")))
                    + "\n" + ns
                    + "\n" + (match.isEmpty() ? "✗ Eşleşmedi, dokun ve kişiye ekle" : "✓ Eşleşti: " + match);
        }
        new AlertDialog.Builder(this)
                .setTitle("Son mesaj bildirimleri")
                .setItems(labels, (d, w) -> {
                    JSONObject o = arr.optJSONObject(w);
                    if (o != null) pickRecentName(o.optJSONArray("names"));
                })
                .setNegativeButton("Kapat", null)
                .show();
    }

    private void pickRecentName(JSONArray names) {
        if (names == null || names.length() == 0) return;
        if (names.length() == 1) {
            assignMessageName(names.optString(0));
            return;
        }
        String[] items = new String[names.length()];
        for (int i = 0; i < items.length; i++) items[i] = names.optString(i);
        new AlertDialog.Builder(this)
                .setTitle("Hangisi gönderenin adı?")
                .setItems(items, (d, w) -> assignMessageName(items[w]))
                .setNegativeButton("İptal", null)
                .show();
    }

    /** Bildirimdeki adı listedeki bir kişinin Instagram/mesaj adı olarak kaydeder. */
    private void assignMessageName(String name) {
        Set<String> saved = sp.getStringSet(CallReceiver.KEY_LIST, null);
        List<String> raws = new ArrayList<>();
        if (saved != null) raws.addAll(saved);
        Collections.sort(raws);
        if (raws.isEmpty()) {
            toast("Önce kişi ekle, sonra bu adı ona bağla.");
            return;
        }
        String[] labels = new String[raws.size()];
        for (int i = 0; i < labels.length; i++) {
            Entry e = Entry.parse(raws.get(i));
            labels[i] = e.name.trim().isEmpty() ? e.number : e.name.replace(";", " · ");
        }
        String clean = name.replace("::", ":").replace(";", " ").trim();
        new AlertDialog.Builder(this)
                .setTitle("\"" + clean + "\" kime ait?")
                .setItems(labels, (d, w) -> {
                    String raw = raws.get(w);
                    Entry e = Entry.parse(raw);
                    String first = e.name.split(";", 2)[0].trim();
                    String newName = first.isEmpty() ? clean : first + ";" + clean;
                    Set<String> copy = new HashSet<>(raws);
                    copy.remove(raw);
                    copy.add(new Entry(newName, e.number, e.pattern, e.strong).serialize());
                    sp.edit().putStringSet(CallReceiver.KEY_LIST, copy).apply();
                    refreshList();
                    toast("\"" + clean + "\" adı " + (first.isEmpty() ? clean : first)
                            + " kişisine eklendi. Bu addan gelen mesajlar artık titretecek.");
                })
                .setNegativeButton("İptal", null)
                .show();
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
        if (notifStatus == null) return; // hafif sürümde mesaj kartı yok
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
        boolean ok = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED;
        if (BuildConfig.FULL) {
            ok = ok && checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        }
        return ok;
    }

    private void askPermissions() {
        List<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.READ_PHONE_STATE);
        perms.add(Manifest.permission.READ_CALL_LOG);
        if (BuildConfig.FULL) perms.add(Manifest.permission.RECEIVE_SMS);
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(perms.toArray(new String[0]), REQ_PERM);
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
