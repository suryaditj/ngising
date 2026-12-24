package id.sinyal.kotak;

import android.app.*;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.media.RingtoneManager;
import android.os.*;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.TextView;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

public class KotakService extends Service {
    private WindowManager wm;
    private TextView box;
    private ScheduledExecutorService exec;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String last = "";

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
        box = new TextView(this);
        box.setText("...");
        box.setTextSize(13);
        box.setTextColor(Color.WHITE);
        box.setBackgroundColor(0xDD111111);
        box.setPadding(18, 10, 18, 10);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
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
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    x = lp.x; y = lp.y;
                    tx = e.getRawX(); ty = e.getRawY();
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    lp.x = x + (int) (e.getRawX() - tx);
                    lp.y = y + (int) (e.getRawY() - ty);
                    wm.updateViewLayout(box, lp);
                }
                return true;
            }
        });
        wm.addView(box, lp);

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
                while ((line = r.readLine()) != null) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(line);
                }
            }
            hasil = sb.toString();
        } catch (Exception e) {
            hasil = "PUTUS";
        }
        final String t = hasil;
        ui.post(() -> tampil(t));
    }

    private void tampil(String t) {
        if (exec.isShutdown()) return;
        SpannableStringBuilder s = new SpannableStringBuilder();
        boolean baru = false;
        for (String line : t.split("\n")) {
            if (s.length() > 0) s.append('\n');
            int a = s.length();
            s.append(line);
            int warna = line.endsWith("BUY") ? 0xFF00E676
                    : line.endsWith("SELL") ? 0xFFFF5252 : 0xFFBBBBBB;
            s.setSpan(new ForegroundColorSpan(warna), a, s.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if ((line.endsWith("BUY") || line.endsWith("SELL")) && !last.contains(line))
                baru = true;
        }
        box.setText(s);
        last = t;
        if (baru) {
            android.media.Ringtone r = RingtoneManager.getRingtone(this,
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
            if (r != null) r.play();
        }
    }

    @Override
    public void onDestroy() {
        exec.shutdownNow();
        wm.removeView(box);
        super.onDestroy();
    }
}
