package id.sinyal.kotak;

import android.app.*;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.*;
import android.view.*;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

public class KotakService extends Service {
    private static final int HIJAU = 0xFF00E676, MERAH = 0xFFFF5252, ABU = 0xFFB8C0CC;
    private WindowManager wm;
    private LinearLayout box;
    private ScheduledExecutorService exec;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String data = "", lama = "";
    private boolean buka = false;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "k", "Kotak Sinyal", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "k")
                .setContentTitle("Kotak Sinyal aktif")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build());

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        final WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                -2, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 20;
        lp.y = 200;

        box.setOnTouchListener(new View.OnTouchListener() {
            int x, y;
            float tx, ty;
            boolean geser;
            public boolean onTouch(View v, MotionEvent e) {
                float dx = e.getRawX() - tx, dy = e.getRawY() - ty;
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    x = lp.x; y = lp.y;
                    tx = e.getRawX(); ty = e.getRawY();
                    geser = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) geser = true;
                    if (geser) {
                        lp.x = x + (int) dx;
                        lp.y = y + (int) dy;
                        wm.updateViewLayout(box, lp);
                    }
                } else if (e.getAction() == MotionEvent.ACTION_UP && !geser) {
                    buka = !buka;
                    gambar();
                }
                return true;
            }
        });
        wm.addView(box, lp);
        gambar();

        exec = Executors.newSingleThreadScheduledExecutor();
        exec.scheduleWithFixedDelay(this::ambil, 0, 3, TimeUnit.SECONDS);
    }

    private void ambil() {
        String hasil;
        try {
            String url = getSharedPreferences("s", MODE_PRIVATE).getString("url", "");
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(4000);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(c.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
            }
            hasil = sb.toString();
        } catch (Exception e) {
            hasil = "PUTUS";
        }
        final String t = hasil;
        ui.post(() -> terima(t));
    }

    private void terima(String t) {
        if (exec.isShutdown()) return;
        data = t;
        String kini = "";
        boolean baru = false;
        for (String line : t.split("\n")) {
            String[] p = line.trim().split("\\s+");
            if (!aktif(p)) continue;
            String k = "[" + p[0] + p[1] + "]";
            kini += k;
            if (!lama.contains(k)) baru = true;
        }
        lama = kini;
        gambar();
        if (baru) {
            Ringtone r = RingtoneManager.getRingtone(this,
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
            if (r != null) r.play();
        }
    }

    private boolean aktif(String[] p) {
        return p.length >= 5 && (p[1].equals("BUY") || p[1].equals("SELL"));
    }

    private int warna(String s) {
        return s.equals("BUY") ? HIJAU : s.equals("SELL") ? MERAH : Color.WHITE;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private TextView teks(String s, int ukuran, int warna) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(ukuran);
        v.setTextColor(warna);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setShadowLayer(6, 0, 1, Color.BLACK);
        return v;
    }

    private void gambar() {
        box.removeAllViews();
        String kosong = data.isEmpty() ? "..."
                : data.contains("OFFLINE") || data.contains("PUTUS") ? "OFFLINE" : "TUNGGU";
        String[] baris = data.split("\n");

        if (!buka) {
            box.setBackground(null);
            box.setPadding(dp(6), dp(4), dp(6), dp(4));
            boolean ada = false;
            for (String line : baris) {
                String[] p = line.trim().split("\\s+");
                if (!aktif(p)) continue;
                box.addView(teks(p[0] + " " + p[1] + "  ＋", 15, warna(p[1])));
                ada = true;
            }
            if (!ada) box.addView(teks(kosong + "  ＋", 15, Color.WHITE));
            return;
        }

        int bingkai = ABU;
        for (String line : baris) {
            String[] p = line.trim().split("\\s+");
            if (aktif(p)) { bingkai = warna(p[1]); break; }
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF2000000);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(2), bingkai);
        box.setBackground(bg);
        box.setPadding(dp(12), dp(10), dp(12), dp(10));

        LinearLayout kepala = new LinearLayout(this);
        kepala.addView(teks("Kotak Sinyal", 12, ABU),
                new LinearLayout.LayoutParams(0, -2, 1));
        kepala.addView(teks("－", 18, Color.WHITE));
        box.addView(kepala, new LinearLayout.LayoutParams(dp(250), -2));

        for (String line : baris) {
            String[] p = line.trim().split("\\s+");
            if (aktif(p)) {
                box.addView(teks((p[1].equals("BUY") ? "▲ " : "▼ ") + p[0] + " " + p[1],
                        17, warna(p[1])));
                LinearLayout row = new LinearLayout(this);
                row.addView(kolom("ENTRY", p[2], Color.WHITE),
                        new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(kolom("SL", p[3], MERAH),
                        new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(kolom("TP", p[4], HIJAU),
                        new LinearLayout.LayoutParams(0, -2, 1));
                box.addView(row, new LinearLayout.LayoutParams(dp(250), -2));
            } else {
                box.addView(teks(line.trim().replace(" ", " · "), 13, ABU));
            }
        }
    }

    private LinearLayout kolom(String judul, String nilai, int w) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.addView(teks(judul, 11, ABU));
        l.addView(teks(nilai, 13, w));
        return l;
    }

    @Override
    public void onDestroy() {
        exec.shutdownNow();
        wm.removeView(box);
        super.onDestroy();
    }
}
