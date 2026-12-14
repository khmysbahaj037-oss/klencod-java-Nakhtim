package com.my.nakhtim;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private TextView statsText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(60, 60, 60, 60);

        GradientDrawable bgGradient = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#0D2818"), Color.parseColor("#1B4332"), Color.parseColor("#081C15")}
        );
        root.setBackground(bgGradient);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(60, 80, 60, 80);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#143627"));
        cardBg.setCornerRadius(50f);
        cardBg.setStroke(3, Color.parseColor("#D4AF37"));
        card.setBackground(cardBg);

        TextView icon = new TextView(this);
        icon.setText("۞");
        icon.setTextSize(42);
        icon.setTextColor(Color.parseColor("#D4AF37"));
        icon.setGravity(Gravity.CENTER);

        TextView title = new TextView(this);
        title.setText("نَـخْـتِـم");
        title.setTextSize(34);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 10, 0, 20);

        TextView desc = new TextView(this);
        desc.setText("رفيقك الدائم لتلاوة القرآن الكريم مع كل فتح لهاتفك");
        desc.setTextSize(15);
        desc.setTextColor(Color.parseColor("#B7E4C7"));
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(0, 0, 0, 40);

        statsText = new TextView(this);
        statsText.setTextSize(16);
        statsText.setTextColor(Color.parseColor("#FFD166"));
        statsText.setGravity(Gravity.CENTER);
        statsText.setPadding(0, 0, 0, 50);
        updateStats();

        Button btnStart = new Button(this);
        btnStart.setText("تفعيل الخدمة الآن");
        btnStart.setTextSize(17);
        btnStart.setTypeface(null, Typeface.BOLD);
        btnStart.setTextColor(Color.parseColor("#081C15"));
        btnStart.setPadding(60, 30, 60, 30);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.parseColor("#D4AF37"));
        btnBg.setCornerRadius(35f);
        btnStart.setBackground(btnBg);

        card.addView(icon);
        card.addView(title);
        card.addView(desc);
        card.addView(statsText);
        card.addView(btnStart);

        root.addView(card);
        setContentView(root);

        btnStart.setOnClickListener(v -> checkPermissionAndStart());
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStats();
    }

    private void updateStats() {
        SharedPreferences prefs = getSharedPreferences("NakhtimData", MODE_PRIVATE);
        int count = prefs.getInt("ayah_index", 0);
        statsText.setText("الآيات المقروءة حتى الآن: " + count);
    }

    private void checkPermissionAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, 100);
            Toast.makeText(this, "يرجى تفعيل إذن الظهور فوق التطبيقات", Toast.LENGTH_LONG).show();
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                try {
                    Intent batteryIntent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    batteryIntent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(batteryIntent);
                    Toast.makeText(this, "اضغط (سماح) ليبقى التطبيق شغالاً دون انقطاع", Toast.LENGTH_LONG).show();
                } catch (Exception ignored) {}
            }
        }

        Intent serviceIntent = new Intent(this, OverlayService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
        Toast.makeText(this, "تم التفعيل بنجاح! أغلق الشاشة وافتحها", Toast.LENGTH_LONG).show();
    }
}
