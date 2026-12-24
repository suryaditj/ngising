package id.sinyal.kotak;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.Locale;
import java.util.concurrent.*;

public class KotakService extends Service {
    private static final int HIJAU = 0xFF4ADE9A, MERAH = 0xFFFF6B6B, KUNING = 0xFFFFC14D,
            ABU = 0xFF9AA4B2, CYAN = 0xFF35E0C8;
    private final String[] PAIR = {"XAU", "BTC"};
    private final float[] ALPHA = {1f, 0.75f, 0.5f};
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private LinearLayout box;
    private ScheduledExecutorService exec;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String data = "", lama = "";
    private boolean buka = true, bisu = false;
    private int pilih = 1, tembus = 0;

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

        bisu = getSharedPreferences("s", MODE_PRIVATE).getBoolean("bisu", false);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        lp = new WindowManager.LayoutParams(-2, -2,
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
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    x = lp.x; y = lp.y;
                    tx = e.getRawX(); ty = e.getRawY();
                    geser = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - tx, dy = e.getRawY() - ty;
                    if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) geser = true;
                    if (geser) {
                        lp.x = x + (int) dx;
                        lp.y = y + (int) dy;
                        wm.updateViewLayout(box, lp);
                    }
                } else if (e.getAction() == MotionEvent.ACTION_UP && !geser && !buka) {
                    buka = true;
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
        if (exec.isShutdown() || t.equals(data)) return;
        data = t;
        String kini = "";
        int barisBaru = -1;
        for (int i = 0; i < 2; i++) {
            String[] p = baris(PAIR[i]);
            if (!aktif(p)) continue;
            String k = "[" + p[0] + p[1] + p[2] + "]";
            kini += k;
            if (!lama.contains(k)) barisBaru = i;
        }
        lama = kini;
        if (barisBaru >= 0) {
            pilih = barisBaru;
            if (!bisu) {
                Ringtone r = RingtoneManager.getRingtone(this,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
                if (r != null) r.play();
            }
        }
        gambar();
    }

    private String[] baris(String pair) {
        for (String line : data.split("\n")) {
            String[] p = line.trim().split("\\s+");
            if (p[0].equals(pair) && p.length > 1) return p;
        }
        return new String[]{pair, "OFFLINE"};
    }

    private boolean aktif(String[] p) {
        return p.length >= 5 && (p[1].equals("BUY") || p[1].equals("SELL"));
    }

    private int warna(String s) {
        return s.equals("BUY") ? HIJAU : s.equals("SELL") ? MERAH
                : s.equals("TUNGGU") ? KUNING : ABU;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable bentuk(int isi, int radius, int garis, int tebal) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(isi);
        g.setCornerRadius(dp(radius));
        g.setStroke(dp(tebal), garis);
        return g;
    }

    private TextView teks(String s, int ukuran, int warna) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(ukuran);
        v.setTextColor(warna);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private TextView tombol(String s, View.OnClickListener klik) {
        TextView v = teks(s, 18, ABU);
        v.setPadding(dp(12), dp(4), dp(4), dp(4));
        v.setOnClickListener(klik);
        return v;
    }

    private Drawable ikonSpeaker(final boolean coret) {
        return new Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                float s = Math.min(b.width(), b.height()) / 24f;
                p.setColor(ABU);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                c.save();
                c.translate(b.exactCenterX() - 12 * s, b.exactCenterY() - 12 * s);
                c.scale(s, s);
                Path g = new Path();
                g.moveTo(3, 9);
                g.lineTo(7, 9);
                g.lineTo(12, 5);
                g.lineTo(12, 19);
                g.lineTo(7, 15);
                g.lineTo(3, 15);
                g.close();
                c.drawPath(g, p);
                if (coret) {
                    c.drawLine(3, 3, 21, 21, p);
                } else {
                    c.drawArc(new RectF(10, 8, 18, 16), -55, 110, false, p);
                    c.drawArc(new RectF(7, 4, 22, 20), -55, 110, false, p);
                }
                c.restore();
            }
            @Override
            public void setAlpha(int a) { p.setAlpha(a); }
            @Override
            public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
            @Override
            public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    private String angka(String s) {
        try {
            String[] d = s.split("\\.");
            String g = String.format(Locale.US, "%,d", Long.parseLong(d[0]));
            return d.length > 1 ? g + "." + d[1] : g;
        } catch (NumberFormatException e) {
            return s;
        }
    }

    private void salin(String isi) {
        ClipboardManager c = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        c.setPrimaryClip(ClipData.newPlainText("sinyal", isi));
        Toast.makeText(this, "Disalin: " + isi, Toast.LENGTH_SHORT).show();
    }

    private void gambar() {
        box.removeAllViews();
        if (!buka) {
            String[] p = baris(PAIR[pilih]);
            TextView b = teks(aktif(p) ? p[1] : "((•))", 13, aktif(p) ? warna(p[1]) : CYAN);
            b.setGravity(Gravity.CENTER);
            b.setBackground(bentuk(0xE6141A22, 28, aktif(p) ? warna(p[1]) : CYAN, 2));
            box.setBackground(null);
            box.setPadding(0, 0, 0, 0);
            box.addView(b, new LinearLayout.LayoutParams(dp(56), dp(56)));
            return;
        }

        box.setBackground(new LayerDrawable(new Drawable[]{
                bentuk(0x00000000, 18, 0x4035E0C8, 5),
                bentuk(0xE6161C25, 15, CYAN, 1)}));
        box.setPadding(dp(14), dp(12), dp(14), dp(8));

        LinearLayout kepala = new LinearLayout(this);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        kepala.addView(teks("((•))  SINYAL LIVE", 13, CYAN),
                new LinearLayout.LayoutParams(0, -2, 1));
        kepala.addView(tombol("—", v -> { buka = false; gambar(); }));
        box.addView(kepala, new LinearLayout.LayoutParams(dp(280), -2));

        for (int i = 0; i < 2; i++) {
            final int n = i;
            String[] p = baris(PAIR[i]);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(8), dp(8));
            row.setBackground(bentuk(0x22FFFFFF, 9, i == pilih ? 0x8835E0C8 : 0x33FFFFFF, 1));
            row.addView(teks(PAIR[i] + "USD", 15, Color.WHITE),
                    new LinearLayout.LayoutParams(0, -2, 1));
            int w = warna(p[1]);
            TextView badge = teks(p[1].equals("TUNGGU") ? "WAIT" : p[1], 12, w);
            badge.setPadding(dp(9), dp(2), dp(9), dp(2));
            badge.setBackground(bentuk((w & 0x00FFFFFF) | 0x33000000, 6, w, 1));
            row.addView(badge);
            row.setOnClickListener(v -> { pilih = n; gambar(); });
            LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(-1, -2);
            m.topMargin = dp(7);
            box.addView(row, m);
        }

        String[] p = baris(PAIR[pilih]);
        boolean ada = aktif(p);
        String[] judul = {"ENTRY:", "SL:", "TP:"};
        LinearLayout grid = new LinearLayout(this);
        grid.setPadding(0, dp(10), 0, dp(10));
        for (int i = 0; i < 3; i++) {
            LinearLayout kol = new LinearLayout(this);
            kol.setOrientation(LinearLayout.VERTICAL);
            kol.addView(teks(judul[i], 11, ABU));
            final String nilai = ada ? p[i + 2] : "";
            kol.addView(teks(ada ? angka(nilai) + " ⧉" : "—", 12, Color.WHITE));
            if (ada) kol.setOnClickListener(v -> salin(nilai));
            grid.addView(kol, new LinearLayout.LayoutParams(0, -2, 1));
        }
        box.addView(grid, new LinearLayout.LayoutParams(-1, -2));

        int k = 0;
        try {
            if (ada) k = 3;
            else if (p[1].equals("TUNGGU")) k = Integer.parseInt(p[2]);
        } catch (Exception e) {
            k = 0;
        }
        FrameLayout bar = new FrameLayout(this);
        bar.setBackground(bentuk(0x22FFFFFF, 7, 0x33FFFFFF, 1));
        GradientDrawable isi = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF1F6F62, 0xFF4ADE80});
        isi.setCornerRadius(dp(7));
        View fill = new View(this);
        fill.setBackground(isi);
        bar.addView(fill, new FrameLayout.LayoutParams(dp(280) * k / 3, -1));
        TextView label = teks("KONFLUENSI: " + k + "/3", 11, Color.WHITE);
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setPadding(dp(10), 0, 0, 0);
        bar.addView(label, new FrameLayout.LayoutParams(-1, -1));
        box.addView(bar, new LinearLayout.LayoutParams(dp(280), dp(26)));

        LinearLayout kaki = new LinearLayout(this);
        kaki.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        kaki.setPadding(0, dp(6), 0, 0);

        ImageView suara = new ImageView(this);
        suara.setImageDrawable(ikonSpeaker(bisu));
        suara.setPadding(dp(8), dp(6), dp(4), dp(6));
        suara.setOnClickListener(v -> {
            bisu = !bisu;
            getSharedPreferences("s", MODE_PRIVATE).edit().putBoolean("bisu", bisu).apply();
            gambar();
        });
        kaki.addView(suara, new LinearLayout.LayoutParams(dp(34), dp(32)));

        final String semua = ada ? PAIR[pilih] + " " + p[1] + " | Entry " + p[2]
                + " | SL " + p[3] + " | TP " + p[4] : "";
        kaki.addView(tombol("⧉", v -> { if (!semua.isEmpty()) salin(semua); }));
        kaki.addView(tombol("↗", v -> {
            tembus = (tembus + 1) % ALPHA.length;
            lp.alpha = ALPHA[tembus];
            wm.updateViewLayout(box, lp);
        }));
        kaki.addView(tombol("—", v -> { buka = false; gambar(); }));
        box.addView(kaki, new LinearLayout.LayoutParams(-1, -2));
    }

    @Override
    public void onDestroy() {
        exec.shutdownNow();
        wm.removeView(box);
        super.onDestroy();
    }
}
