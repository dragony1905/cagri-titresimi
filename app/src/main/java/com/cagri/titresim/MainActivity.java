package com.cagri.titresim;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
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
import java.util.Set;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 100;
    private static final int REQ_PERM = 101;

    private SharedPreferences sp;
    private LinearLayout listBox;
    private TextView permInfo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences(CallReceiver.PREFS, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(24));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Çağrı Titreşimi");
        title.setTextSize(24);
        root.addView(title);

        permInfo = new TextView(this);
        permInfo.setPadding(0, dp(8), 0, dp(8));
        root.addView(permInfo);

        Switch swOn = new Switch(this);
        swOn.setText("Uygulama açık");
        swOn.setChecked(sp.getBoolean(CallReceiver.KEY_ON, true));
        swOn.setOnCheckedChangeListener((btn, checked) ->
                sp.edit().putBoolean(CallReceiver.KEY_ON, checked).apply());
        root.addView(swOn);

        Switch swAll = new Switch(this);
        swAll.setText("Tüm aramalarda titret (liste yok sayılır)");
        swAll.setChecked(sp.getBoolean(CallReceiver.KEY_ALL, false));
        swAll.setOnCheckedChangeListener((btn, checked) ->
                sp.edit().putBoolean(CallReceiver.KEY_ALL, checked).apply());
        root.addView(swAll);

        TextView listTitle = new TextView(this);
        listTitle.setText("Titreşim verilecek kişiler");
        listTitle.setTextSize(18);
        listTitle.setPadding(0, dp(20), 0, dp(8));
        root.addView(listTitle);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        addButton(root, "Kişi ekle", v -> {
            Intent pick = new Intent(Intent.ACTION_PICK,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
            startActivityForResult(pick, REQ_PICK);
        });

        addButton(root, "İzinleri ver", v -> requestPermissions(new String[]{
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG}, REQ_PERM));

        addButton(root, "Test titreşimi", v -> {
            if (!CallReceiver.vibrate(this, new long[]{0, 700, 300, 700})) {
                Toast.makeText(this, "Bu cihazda titreşim motoru yok", Toast.LENGTH_SHORT).show();
            }
        });

        addButton(root, "Pil kısıtlamasını kaldır", v ->
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));

        TextView note = new TextView(this);
        note.setPadding(0, dp(20), 0, 0);
        note.setText("Not: Titreşim alarm olarak verilir, bu yüzden sessiz modda da çalışması beklenir. "
                + "Bazı telefonlarda (Xiaomi, Huawei, Samsung vb.) uygulamayı pil kısıtlamasından "
                + "muaf tutman ve otomatik başlatmaya izin vermen gerekebilir. "
                + "Kişi bazlı mod için \"İzinleri ver\" adımı şart, çünkü arayan numarayı görmek için "
                + "arama kaydı izni gerekir.");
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

    private void refreshList() {
        listBox.removeAllViews();

        Set<String> saved = sp.getStringSet(CallReceiver.KEY_LIST, null);
        List<String> items = new ArrayList<>();
        if (saved != null) items.addAll(saved);
        Collections.sort(items);

        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Henüz kişi eklenmedi.");
            listBox.addView(empty);
            return;
        }

        for (String entry : items) {
            int cut = entry.indexOf("::");
            String name = cut >= 0 ? entry.substring(0, cut) : entry;
            String num = cut >= 0 ? entry.substring(cut + 2) : "";

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView label = new TextView(this);
            label.setText(name + "\n" + num);
            row.addView(label, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button del = new Button(this);
            del.setText("Sil");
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

    private void updatePermInfo() {
        boolean ok = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED;
        permInfo.setText(ok
                ? "İzinler: tamam ✓"
                : "İzinler: eksik. Aşağıdan \"İzinleri ver\"e dokun.");
    }

    private Button addButton(LinearLayout root, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        root.addView(b);
        return b;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
