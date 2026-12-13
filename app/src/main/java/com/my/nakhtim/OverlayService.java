package com.my.nakhtim;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class OverlayService extends Service {

    private WindowManager windowManager;
    private View overlayView;
    private BroadcastReceiver unlockReceiver;
    private int currentIndex = 0;
    private boolean isTafsirVisible = false;
    private List<String> quranList = new ArrayList<>();
    private List<String> tafsirList = new ArrayList<>();

    private final String[] surahNames = {
        "الفاتحة","البقرة","آل عمران","النساء","المائدة","الأنعام","الأعراف","الأنفال","التوبة","يونس",
        "هود","يوسف","الرعد","إبراهيم","الحجر","النحل","الإسراء","الكهف","مريم","طه",
        "الأنبياء","الحج","المؤمنون","النور","الفرقان","الشعراء","النمل","القصص","العنكبوت","الروم",
        "لقمان","السجدة","الأحزاب","سبأ","فاطر","يس","الصافات","ص","الزمر","غافر",
        "فصلت","الشورى","الزخرف","الدخان","الجاثية","الأحقاف","محمد","الفتح","الحجرات","ق",
        "الذاريات","الطور","النجم","القمر","الرحمن","الواقعة","الحديد","المجادلة","الحشر","الممتحنة",
        "الصف","الجمعة","المنافقون","التغابن","الطلاق","التحريم","الملك","القلم","الحاقة","المعارج",
        "نوح","الجن","المزمل","المدثر","القيامة","الإنسان","المرسلات","النبأ","النازعات","عبس",
        "التكوير","الانفطار","المطففين","الانشقاق","البروج","الطارق","الأعلى","الغاشية","الفجر","البلد",
        "الشمس","الليل","الضحى","الشرح","التين","العلق","القدر","البينة","الزلزلة","العاديات",
        "القارعة","التكاثر","العصر","الهمزة","الفيل","قريش","الماعون","الكوثر","الكافرون","النصر",
        "المسد","الإخلاص","الفلق","الناس"
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundNotification();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        loadFileFromAssets("quran.txt", quranList);
        loadFileFromAssets("tafsir.txt", tafsirList);
        unlockReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (Intent.ACTION_USER_PRESENT.equals(intent.getAction())) {
                    showAyahPopup();
                }
            }
        };
        registerReceiver(unlockReceiver, new IntentFilter(Intent.ACTION_USER_PRESENT));
    }

    private void loadFileFromAssets(String fileName, List<String> targetList) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(getAssets().open(fileName), "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("|")) targetList.add(line.trim());
            }
            reader.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String[] getFormattedAyah(int index) {
        if (quranList.isEmpty()) {
            return new String[]{"سورة الفاتحة • آية 1", "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "التفسير غير متوفر"};
        }
        int safeIdx = Math.floorMod(index, quranList.size());
        String raw = quranList.get(safeIdx);
        String[] parts = raw.split("\\|", 3);
        String tafsirText = "التفسير غير متوفر.";
        if (!tafsirList.isEmpty() && safeIdx < tafsirList.size()) {
            String[] tParts = tafsirList.get(safeIdx).split("\\|", 3);
            tafsirText = (tParts.length == 3) ? tParts[2].trim() : tafsirList.get(safeIdx);
        }
        if (parts.length == 3) {
            int sNum = Integer.parseInt(parts[0].trim());
            String sName = (sNum >= 1 && sNum <= 114) ? surahNames[sNum - 1] : "";
            return new String[]{"سورة " + sName + " • آية " + parts[1].trim(), parts[2].trim(), tafsirText};
        }
        return new String[]{"آية", raw, tafsirText};
    }

    private void startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel("nakhtim_channel", "خدمة آية", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
            Notification notification = new Notification.Builder(this, "nakhtim_channel")
                    .setContentTitle("تطبيق آية")
                    .setContentText("مُفعّل لعرض الآيات والتفسير")
                    .setSmallIcon(android.R.drawable.ic_dialog_info).build();
            startForeground(1, notification);
        }
    }
    private void showAyahPopup() {
        if (overlayView != null) return;
        SharedPreferences prefs = getSharedPreferences("NakhtimData", MODE_PRIVATE);
        currentIndex = prefs.getInt("ayah_index", 0);
        isTafsirVisible = false;

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(35, 35, 35, 35);
        wrapper.setGravity(Gravity.CENTER);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(45, 50, 45, 45);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#143627"), Color.parseColor("#0B2017")}
        );
        bg.setCornerRadius(50f);
        bg.setStroke(3, Color.parseColor("#D4AF37"));
        card.setBackground(bg);

        String[] initialData = getFormattedAyah(currentIndex);
        TextView tvHeader = new TextView(this);
        tvHeader.setText("۞  " + initialData[0] + "  ۞");
        tvHeader.setTextColor(Color.parseColor("#D4AF37"));
        tvHeader.setTextSize(16);
        tvHeader.setTypeface(null, Typeface.BOLD);
        tvHeader.setGravity(Gravity.CENTER);
        tvHeader.setPadding(0, 0, 0, 15);

        ScrollView scrollView = new ScrollView(this);
        int maxHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.44);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, maxHeight);
        scrollParams.setMargins(0, 10, 0, 25);
        scrollView.setLayoutParams(scrollParams);

        LinearLayout contentBox = new LinearLayout(this);
        contentBox.setOrientation(LinearLayout.VERTICAL);
        contentBox.setGravity(Gravity.CENTER);

        TextView tvAyah = new TextView(this);
        tvAyah.setText(initialData[1]);
        tvAyah.setTextColor(Color.WHITE);
        tvAyah.setTextSize(23);
        tvAyah.setTypeface(Typeface.SERIF);
        tvAyah.setLineSpacing(14f, 1.15f);
        tvAyah.setGravity(Gravity.CENTER);
        tvAyah.setPadding(10, 10, 10, 20);

        TextView tvTafsir = new TextView(this);
        tvTafsir.setText("التفسير الميسر:\n" + initialData[2]);
        tvTafsir.setTextColor(Color.parseColor("#FDE68A"));
        tvTafsir.setTextSize(17);
        tvTafsir.setLineSpacing(10f, 1.15f);
        tvTafsir.setGravity(Gravity.CENTER);
        tvTafsir.setPadding(25, 25, 25, 25);
        GradientDrawable tafsirBg = new GradientDrawable();
        tafsirBg.setColor(Color.parseColor("#081C15"));
        tafsirBg.setCornerRadius(25f);
        tafsirBg.setStroke(1, Color.parseColor("#D4AF37"));
        tvTafsir.setBackground(tafsirBg);
        tvTafsir.setVisibility(View.GONE);

        contentBox.addView(tvAyah);
        contentBox.addView(tvTafsir);
        scrollView.addView(contentBox);

        Button btnTafsir = createStyledButton("التفسير الميسر 📖", "#173F2E", "#FFD166");
        LinearLayout.LayoutParams tafsirBtnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tafsirBtnParams.setMargins(10, 0, 10, 20);
        btnTafsir.setLayoutParams(tafsirBtnParams);

        btnTafsir.setOnClickListener(v -> {
            isTafsirVisible = !isTafsirVisible;
            tvTafsir.setVisibility(isTafsirVisible ? View.VISIBLE : View.GONE);
            btnTafsir.setText(isTafsirVisible ? "إخفاء التفسير ▲" : "التفسير الميسر 📖");
        });

        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER);
        navRow.setPadding(0, 0, 0, 18);

        Button btnPrev = createStyledButton("السابقة", "#1E4D38", "#B7E4C7");
        Button btnNext = createStyledButton("التالية", "#1E4D38", "#B7E4C7");
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        navParams.setMargins(10, 0, 10, 0);
        btnPrev.setLayoutParams(navParams);
        btnNext.setLayoutParams(navParams);

        btnPrev.setOnClickListener(v -> {
            currentIndex--;
            String[] d = getFormattedAyah(currentIndex);
            tvHeader.setText("۞  " + d[0] + "  ۞");
            tvAyah.setText(d[1]);
            tvTafsir.setText("التفسير الميسر:\n" + d[2]);
            scrollView.scrollTo(0, 0);
        });
        btnNext.setOnClickListener(v -> {
            currentIndex++;
            String[] d = getFormattedAyah(currentIndex);
            tvHeader.setText("۞  " + d[0] + "  ۞");
            tvAyah.setText(d[1]);
            tvTafsir.setText("التفسير الميسر:\n" + d[2]);
            scrollView.scrollTo(0, 0);
        });
        navRow.addView(btnNext);
        navRow.addView(btnPrev);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER);

        Button btnDone = createStyledButton("قرأتها ✓", "#D4AF37", "#081C15");
        Button btnPostpone = createStyledButton("تأجيل ⏳", "#2D3A3A", "#E0E0E0");
        LinearLayout.LayoutParams actParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        actParams.setMargins(10, 0, 10, 0);
        btnDone.setLayoutParams(actParams);
        btnPostpone.setLayoutParams(actParams);

        btnDone.setOnClickListener(v -> {
            prefs.edit().putInt("ayah_index", currentIndex + 1).apply();
            removePopup();
        });
        btnPostpone.setOnClickListener(v -> {
            prefs.edit().putInt("ayah_index", currentIndex).apply();
            removePopup();
        });
        actionRow.addView(btnDone);
        actionRow.addView(btnPostpone);

        card.addView(tvHeader);
        card.addView(scrollView);
        card.addView(btnTafsir);
        card.addView(navRow);
        card.addView(actionRow);
        wrapper.addView(card);
        overlayView = wrapper;

        int layoutFlag = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.CENTER;
        windowManager.addView(overlayView, params);
    }

    private Button createStyledButton(String text, String bgColor, String textColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextSize(14);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(Color.parseColor(textColor));
        btn.setPadding(20, 20, 20, 20);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(bgColor));
        shape.setCornerRadius(25f);
        btn.setBackground(shape);
        return btn;
    }

    private void removePopup() {
        if (overlayView != null) {
            windowManager.removeView(overlayView);
            overlayView = null;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (unlockReceiver != null) unregisterReceiver(unlockReceiver);
        removePopup();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
