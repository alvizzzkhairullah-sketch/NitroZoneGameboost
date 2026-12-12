package com.nitrozone.hud;

import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
    SharedPreferences p;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("p", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#08080b"));
        root.setPadding(40, 80, 40, 40);

        TextView t = new TextView(this);
        t.setText("NITRO ZONE HUD"); t.setTextColor(Color.parseColor("#ff1f3d")); t.setTextSize(22);
        t.setTypeface(null, android.graphics.Typeface.BOLD_ITALIC);
        root.addView(t);

        root.addView(sw("Live HUD (FPS, CPU, GPU, baterai, jam)", "hud"));
        root.addView(sw("Crosshair", "cross"));

        root.addView(label("Gaya crosshair"));
        RadioGroup rg = new RadioGroup(this); rg.setOrientation(RadioGroup.HORIZONTAL);
        String[] names = {"Dot", "Cross", "Circle"};
        for (int i = 0; i < 3; i++) {
            RadioButton r = new RadioButton(this); r.setText(names[i]); r.setTextColor(Color.WHITE); r.setId(100 + i);
            rg.addView(r);
        }
        rg.check(100 + p.getInt("style", 1));
        rg.setOnCheckedChangeListener((g, id) -> { p.edit().putInt("style", id - 100).apply(); refresh(); });
        root.addView(rg);

        root.addView(label("Ukuran"));
        SeekBar sb = new SeekBar(this); sb.setMax(60); sb.setProgress(p.getInt("size", 24));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) { p.edit().putInt("size", Math.max(8, v)).apply(); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { refresh(); }
        });
        root.addView(sb);

        root.addView(label("Warna"));
        LinearLayout cl = new LinearLayout(this);
        int[] cols = {Color.RED, Color.GREEN, Color.CYAN, Color.YELLOW, Color.WHITE};
        for (int c : cols) {
            Button bt = new Button(this); bt.setBackgroundColor(c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 90, 1); lp.setMargins(6, 6, 6, 6);
            bt.setLayoutParams(lp);
            bt.setOnClickListener(v -> { p.edit().putInt("color", c).apply(); refresh(); });
            cl.addView(bt);
        }
        root.addView(cl);

        Button start = new Button(this); start.setText("START OVERLAY");
        start.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                Toast.makeText(this, "Izinkan 'tampil di atas app lain' lalu tekan lagi", Toast.LENGTH_LONG).show();
            } else startForegroundService(new Intent(this, OverlayService.class));
        });
        Button stop = new Button(this); stop.setText("STOP OVERLAY");
        stop.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));
        root.addView(start); root.addView(stop);

        TextView n = new TextView(this);
        n.setText("HUD membaca data dari modul Nitro Zone via root (su). Beri izin root saat diminta.");
        n.setTextColor(Color.GRAY); n.setGravity(Gravity.START); n.setPadding(0, 30, 0, 0);
        root.addView(n);
        setContentView(root);
    }

    TextView label(String s) { TextView t = new TextView(this); t.setText(s); t.setTextColor(Color.LTGRAY); t.setPadding(0, 30, 0, 0); return t; }

    Switch sw(String text, String key) {
        Switch s = new Switch(this); s.setText(text); s.setTextColor(Color.WHITE); s.setPadding(0, 30, 0, 0);
        s.setChecked(p.getBoolean(key, true));
        s.setOnCheckedChangeListener((c, v) -> { p.edit().putBoolean(key, v).apply(); refresh(); });
        return s;
    }

    void refresh() {
        if (Settings.canDrawOverlays(this) && OverlayRunning.on) startForegroundService(new Intent(this, OverlayService.class));
    }
}
