package com.nitrozone.hud;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.*;
import android.os.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.TextView;
import org.json.JSONObject;
import java.io.*;

public class OverlayService extends Service {
    static final String NZ = "sh /data/adb/modules/nitrozone/bin/nz stats hud fps";
    WindowManager wm;
    TextView hud;
    View cross;
    volatile boolean running;
    Thread worker;
    java.lang.Process su;
    Handler ui = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent in, int f, int id) {
        startFg();
        OverlayRunning.on = true;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        removeViews();
        SharedPreferences p = getSharedPreferences("p", MODE_PRIVATE);
        if (p.getBoolean("cross", true)) addCross(p);
        if (p.getBoolean("hud", true)) addHud(p);
        if (p.getBoolean("hud", true) && worker == null) startWorker();
        if (!p.getBoolean("hud", true)) stopWorker();
        return START_STICKY;
    }

    void startFg() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("nz", "Nitro Zone", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "nz").setContentTitle("Nitro Zone HUD aktif")
                .setSmallIcon(android.R.drawable.ic_menu_compass).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
    }

    int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    WindowManager.LayoutParams lp(int w, int h, int gravity) {
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        l.gravity = gravity;
        return l;
    }

    void addCross(SharedPreferences p) {
        final int style = p.getInt("style", 1), size = dp(p.getInt("size", 24)), color = p.getInt("color", Color.RED);
        cross = new View(this) {
            @Override protected void onDraw(Canvas c) {
                Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
                pt.setColor(color); pt.setStrokeWidth(dp(2)); pt.setStyle(Paint.Style.STROKE);
                float cx = getWidth() / 2f, cy = getHeight() / 2f, r = size / 2f;
                if (style == 0) { pt.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, dp(3), pt); }
                else if (style == 1) { float g = dp(4); c.drawLine(cx - r, cy, cx - g, cy, pt); c.drawLine(cx + g, cy, cx + r, cy, pt);
                    c.drawLine(cx, cy - r, cx, cy - g, pt); c.drawLine(cx, cy + g, cx, cy + r, pt);
                    pt.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, dp(1.5f), pt); }
                else { c.drawCircle(cx, cy, r, pt); pt.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, dp(2), pt); }
            }
        };
        wm.addView(cross, lp(size + dp(8), size + dp(8), Gravity.CENTER));
    }

    void addHud(SharedPreferences p) {
        hud = new TextView(this);
        hud.setTextColor(Color.WHITE); hud.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hud.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hud.setBackgroundColor(0x99000000); hud.setPadding(dp(8), dp(4), dp(8), dp(4));
        hud.setText("Nitro Zone ...");
        WindowManager.LayoutParams l = lp(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        l.x = dp(8); l.y = dp(24);
        wm.addView(hud, l);
    }

    void removeViews() {
        try { if (cross != null) wm.removeView(cross); } catch (Exception e) {}
        try { if (hud != null) wm.removeView(hud); } catch (Exception e) {}
        cross = null; hud = null;
    }

    void startWorker() {
        running = true;
        worker = new Thread(() -> {
            BufferedWriter in = null; BufferedReader out = null;
            while (running) {
                String line = null;
                try {
                    if (su == null) {
                        su = Runtime.getRuntime().exec("su");
                        in = new BufferedWriter(new OutputStreamWriter(su.getOutputStream()));
                        out = new BufferedReader(new InputStreamReader(su.getInputStream()));
                    }
                    in.write(NZ + "\n"); in.flush();
                    line = out.readLine();
                } catch (Exception e) { su = null; }
                final String txt = format(line);
                ui.post(() -> { if (hud != null) hud.setText(txt); });
                try { Thread.sleep(1000); } catch (InterruptedException e) { break; }
            }
        });
        worker.start();
    }

    void stopWorker() {
        running = false;
        if (worker != null) worker.interrupt();
        worker = null;
        if (su != null) { su.destroy(); su = null; }
    }

    String format(String j) {
        try {
            JSONObject o = new JSONObject(j);
            String gpu = o.getInt("gpu") < 0 ? "N/A" : o.getInt("gpu") + "%";
            return "FPS " + o.getInt("fps") + "\n"
                    + "CPU " + o.getInt("cpu") + "% " + o.getInt("cpu_mhz") + "MHz " + o.getInt("cpu_t") + "C\n"
                    + "GPU " + gpu + " " + o.getInt("gpu_mhz") + "MHz\n"
                    + "BAT " + o.getInt("bat") + "% " + o.getInt("bat_t") + "C " + o.getInt("bat_ma") + "mA\n"
                    + o.getString("time");
        } catch (Exception e) {
            return "Root/modul tidak terdeteksi\n" + new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date());
        }
    }

    @Override public void onDestroy() { OverlayRunning.on = false; stopWorker(); removeViews(); super.onDestroy(); }
}
