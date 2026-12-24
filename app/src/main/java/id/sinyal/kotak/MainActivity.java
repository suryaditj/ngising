package id.sinyal.kotak;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences p = getSharedPreferences("s", MODE_PRIVATE);

        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(40, 80, 40, 40);

        EditText url = new EditText(this);
        url.setHint("http://IP_VPS:8088/kunci");
        url.setText(p.getString("url", ""));
        Button start = new Button(this);
        start.setText("Mulai");
        Button stop = new Button(this);
        stop.setText("Stop");
        l.addView(url);
        l.addView(start);
        l.addView(stop);
        setContentView(l);

        start.setOnClickListener(v -> {
            p.edit().putString("url", url.getText().toString().trim()).apply();
            if (!Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
            startForegroundService(new Intent(this, KotakService.class));
        });
        stop.setOnClickListener(v -> stopService(new Intent(this, KotakService.class)));
    }
}
