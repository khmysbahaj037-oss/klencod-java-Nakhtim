package com.my.nakhtim;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class OverlayService extends Service {

    private WindowManager windowManager;
    private View overlayView;
    private BroadcastReceiver unlockReceiver;
    private int currentIndex = 0;
    private boolean isTafsirVisible = false;
    private List<String> quranList = new ArrayList<>();
    private List<String> tafsirList = new ArrayList<>();

    private MediaPlayer mediaPlayer;
    private Handler audioHandler = new Handler(Looper.getMainLooper());
    private boolean isPlayingAudio = false;
    private TextView currentAudioIcon;

    private final List<String> surahNames = Arrays.asList(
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
    );

    private final String[] juzNames = {
        "الجزء الأول","الجزء الثاني","الجزء الثالث","الجزء الرابع","الجزء الخامس",
        "الجزء السادس","الجزء السابع","الجزء الثامن","الجزء التاسع","الجزء العاشر",
        "الجزء الحادي عشر","الجزء الثاني عشر","الجزء الثالث عشر","الجزء الرابع عشر","الجزء الخامس عشر",
        "الجزء السادس عشر","الجزء السابع عشر","الجزء الثامن عشر","الجزء التاسع عشر","الجزء العشرون",
        "الجزء الحادي والعشرون","الجزء الثاني والعشرون","الجزء الثالث والعشرون","الجزء الرابع والعشرون","الجزء الخامس والعشرون",
        "الجزء السادس والعشرون","الجزء السابع والعشرون","الجزء الثامن والعشرون","الجزء التاسع والعشرون","الجزء الثلاثون"
    };

    private final int[][] juzStarts = {
        {1,1},{2,142},{2,253},{3,93},{4,24},{4,148},{5,82},{6,111},{7,88},{8,41},
        {9,93},{11,6},{12,53},{15,1},{17,1},{18,75},{21,1},{23,1},{25,21},{27,56},
        {29,46},{33,31},{36,28},{39,32},{41,47},{46,1},{51,31},{58,1},{67,1},{78,1}
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundNotification();
        return START_STICKY;
    }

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

    private boolean isNightTime() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return (hour >= 18 || hour < 6);
    }

    private String toArabicDigits(String numberStr) {
        char[] arabicChars = {'٠','١','٢','٣','٤','٥','٦','٧','٨','٩'};
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < numberStr.length(); i++) {
            char ch = numberStr.charAt(i);
            if (ch >= '0' && ch <= '9') {
                builder.append(arabicChars[ch - '0']);
            } else {
                builder.append(ch);
            }
        }
        return builder.toString();
    }

    private String getJuzName(int surah, int ayah) {
        int juzIndex = 0;
        for (int i = 0; i < juzStarts.length; i++) {
            int s = juzStarts[i][0];
            int a = juzStarts[i][1];
            if (surah > s || (surah == s && ayah >= a)) {
                juzIndex = i;
            } else {
                break;
            }
        }
        return juzNames[juzIndex];
    }

    private Typeface getQuranTypeface() {
        String[] possibleFonts = {"hafs.ttf", "uthmanic.ttf", "quran.ttf", "amiri.ttf"};
        for (String fontPath : possibleFonts) {
            try {
                return Typeface.createFromAsset(getAssets(), fontPath);
            } catch (Exception ignored) {}
        }
        return Typeface.SERIF;
    }

    private int findAyahIndex(int targetSurah, int targetAyah) {
        int firstAyahOfSurah = -1;
        int lastAyahOfSurah = -1;
        for (int i = 0; i < quranList.size(); i++) {
            String[] parts = quranList.get(i).split("\\|", 3);
            if (parts.length >= 2) {
                try {
                    int s = Integer.parseInt(parts[0].trim());
                    int a = Integer.parseInt(parts[1].trim());
                    if (s == targetSurah) {
                        if (firstAyahOfSurah == -1) firstAyahOfSurah = i;
                        lastAyahOfSurah = i;
                        if (a == targetAyah) return i;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        if (targetAyah <= 1 && firstAyahOfSurah != -1) return firstAyahOfSurah;
        if (lastAyahOfSurah != -1) return lastAyahOfSurah;
        return 0;
    }

        private List<String> getFormattedAyah(int index) {
        if (quranList.isEmpty()) {
            return Arrays.asList("سُورَةُ الفَاتِحَةِ", "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ \u06DD١", "التفسير غير متوفر", "1", "1", "الجزء الأول", "١");
        }
        int safeIdx = Math.floorMod(index, quranList.size());
        String raw = quranList.get(safeIdx);
        List<String> parts = Arrays.asList(raw.split("\\|", 3));
        String tafsirText = "التفسير غير متوفر.";
        if (!tafsirList.isEmpty() && safeIdx < tafsirList.size()) {
            List<String> tParts = Arrays.asList(tafsirList.get(safeIdx).split("\\|", 3));
            tafsirText = (tParts.size() == 3) ? tParts.get(2).trim() : tafsirList.get(safeIdx);
        }
        if (parts.size() == 3) {
            int sNum = Integer.parseInt(parts.get(0).trim());
            int aNum = Integer.parseInt(parts.get(1).trim());
            String sName = (sNum >= 1 && sNum <= 114) ? surahNames.get(sNum - 1) : "";
            String ayahNumRaw = parts.get(1).trim();
            String ayahNumAr = toArabicDigits(ayahNumRaw);
            
            String cleanText = parts.get(2).trim()
                    .replaceAll("[\\u06DF\\u06E0\\u06E1\\u06E2\\u06E5\\u06E6\\u06E9\\u06EA\\u06EB\\u06EC\\u06ED\\u06DD\\u06DE\\uFD3E\\uFD3F]", "")
                    .replace("  ", " ")
                    .trim();
            
            String fullAyahWithBadge = cleanText + "  \u06DD" + ayahNumAr;
            String juzName = getJuzName(sNum, aNum);
            return Arrays.asList("سُورَةُ " + sName, fullAyahWithBadge, tafsirText, parts.get(0).trim(), ayahNumRaw, juzName, ayahNumAr);
        }
        return Arrays.asList("آية", raw, tafsirText, "1", "1", "الجزء الأول", "١");
    }


    private void startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel("nakhtim_channel", "خدمة آية", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
            Notification notification = new Notification.Builder(this, "nakhtim_channel")
                    .setContentTitle("تطبيق نختم")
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

        boolean night = isNightTime();
        Typeface quranFont = getQuranTypeface();

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(24, 24, 24, 24);
        wrapper.setGravity(Gravity.CENTER);

        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(34, 30, 34, 34);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(night ? "#0D0D0D" : "#FAF6EB"));
        bg.setCornerRadius(36f);
        bg.setStroke(4, Color.parseColor(night ? "#2D5A44" : "#8FA98B"));
        card.setBackground(bg);

        List<String> initialData = getFormattedAyah(currentIndex);

        LinearLayout topMetaRow = new LinearLayout(this);
        topMetaRow.setOrientation(LinearLayout.HORIZONTAL);
        topMetaRow.setGravity(Gravity.CENTER_VERTICAL);
        topMetaRow.setPadding(12, 4, 12, 12);

        TextView tvAyahBadgeTop = new TextView(this);
                tvAyahBadgeTop.setText("آيَةُ  \u06DD" + initialData.get(6));

        tvAyahBadgeTop.setTextColor(Color.parseColor(night ? "#8AB89E" : "#3E5C47"));
        tvAyahBadgeTop.setTextSize(14);
        tvAyahBadgeTop.setTypeface(quranFont, Typeface.BOLD);
        tvAyahBadgeTop.setPadding(18, 6, 18, 6);
        GradientDrawable badgeShape = new GradientDrawable();
        badgeShape.setColor(Color.parseColor(night ? "#16241D" : "#EFE9D8"));
        badgeShape.setCornerRadius(50f);
        badgeShape.setStroke(2, Color.parseColor(night ? "#2D5A44" : "#9BB397"));
        tvAyahBadgeTop.setBackground(badgeShape);

        View topSpacer = new View(this);
        topSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));

        TextView tvJuzTop = new TextView(this);
        tvJuzTop.setText(initialData.get(5));
        tvJuzTop.setTextColor(Color.parseColor(night ? "#8AB89E" : "#3E5C47"));
        tvJuzTop.setTextSize(15);
        tvJuzTop.setTypeface(quranFont, Typeface.BOLD);
        tvJuzTop.setPadding(14, 6, 14, 6);

        topMetaRow.addView(tvAyahBadgeTop);
        topMetaRow.addView(topSpacer);
        topMetaRow.addView(tvJuzTop);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(14, 10, 14, 10);
        GradientDrawable headerBanner = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                night ? new int[]{Color.parseColor("#13261D"), Color.parseColor("#1B3327"), Color.parseColor("#13261D")}
                      : new int[]{Color.parseColor("#DCE7D7"), Color.parseColor("#F5EFE0"), Color.parseColor("#DCE7D7")}
        );
        headerBanner.setCornerRadius(20f);
        headerBanner.setStroke(3, Color.parseColor(night ? "#366950" : "#7E9E7B"));
        headerRow.setBackground(headerBanner);

        final TextView btnAudioIcon = createMiniIcon("🔊", night);
        currentAudioIcon = btnAudioIcon;

        TextView tvHeader = new TextView(this);
        tvHeader.setText("❁  " + initialData.get(0) + " ▾  ❁");
        tvHeader.setTextColor(Color.parseColor(night ? "#E8F0EC" : "#1B2E21"));
        tvHeader.setTextSize(20);
        tvHeader.setTypeface(quranFont, Typeface.BOLD);
        tvHeader.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tvHeader.setLayoutParams(headerParams);

        final TextView btnShareIcon = createMiniIcon("📤", night);

        headerRow.addView(btnAudioIcon);
        headerRow.addView(tvHeader);
        headerRow.addView(btnShareIcon);

        final LinearLayout pickerBox = new LinearLayout(this);
        pickerBox.setOrientation(LinearLayout.VERTICAL);
        pickerBox.setPadding(24, 22, 24, 22);
        GradientDrawable pickerBg = new GradientDrawable();
        pickerBg.setColor(Color.parseColor(night ? "#161B18" : "#EFE9D8"));
        pickerBg.setCornerRadius(20f);
        pickerBg.setStroke(2, Color.parseColor(night ? "#366950" : "#8FA98B"));
        pickerBox.setBackground(pickerBg);
        LinearLayout.LayoutParams pickerBoxParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pickerBoxParams.setMargins(0, 14, 0, 6);
        pickerBox.setLayoutParams(pickerBoxParams);
        pickerBox.setVisibility(View.GONE);

        TextView tvPickerTitle = new TextView(this);
        tvPickerTitle.setText("انتقال سريع إلى سورة وآية:");
        tvPickerTitle.setTextColor(Color.parseColor(night ? "#A3C9B5" : "#243D2C"));
        tvPickerTitle.setTextSize(15);
        tvPickerTitle.setTypeface(null, Typeface.BOLD);
        tvPickerTitle.setGravity(Gravity.CENTER);
        tvPickerTitle.setPadding(0, 0, 0, 12);

        LinearLayout pickerInputsRow = new LinearLayout(this);
        pickerInputsRow.setOrientation(LinearLayout.HORIZONTAL);
        pickerInputsRow.setGravity(Gravity.CENTER_VERTICAL);

        List<String> numberedSurahs = new ArrayList<>();
        for (int i = 0; i < surahNames.size(); i++) {
            numberedSurahs.add((i + 1) + ". سورة " + surahNames.get(i));
        }
        final Spinner spinnerSurah = new Spinner(this);
        ArrayAdapter<String> surahAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, numberedSurahs);
        spinnerSurah.setAdapter(surahAdapter);
        GradientDrawable spinnerBg = new GradientDrawable();
        spinnerBg.setColor(Color.parseColor("#FFFFFF"));
        spinnerBg.setCornerRadius(14f);
        spinnerBg.setStroke(2, Color.parseColor("#8FA98B"));
        spinnerSurah.setBackground(spinnerBg);
        LinearLayout.LayoutParams spParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.6f);
        spParams.setMargins(6, 0, 6, 0);
        spinnerSurah.setLayoutParams(spParams);

        final EditText etAyahNum = new EditText(this);
        etAyahNum.setHint("رقم الآية");
        etAyahNum.setInputType(InputType.TYPE_CLASS_NUMBER);
        etAyahNum.setGravity(Gravity.CENTER);
        etAyahNum.setTextColor(Color.parseColor("#111111"));
        etAyahNum.setHintTextColor(Color.parseColor("#777777"));
        etAyahNum.setTextSize(15);
        etAyahNum.setPadding(12, 16, 12, 16);
        GradientDrawable etBg = new GradientDrawable();
        etBg.setColor(Color.parseColor("#FFFFFF"));
        etBg.setCornerRadius(14f);
        etBg.setStroke(2, Color.parseColor("#8FA98B"));
        etAyahNum.setBackground(etBg);
        LinearLayout.LayoutParams etParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        etParams.setMargins(6, 0, 6, 0);
        etAyahNum.setLayoutParams(etParams);

        pickerInputsRow.addView(spinnerSurah);
        pickerInputsRow.addView(etAyahNum);

        Button btnGoAyah = createStyledButton("انتقال وحفظ الموضع ✓",
                night ? "#2D5A44" : "#3E5C47",
                "#FFFFFF", night);
        LinearLayout.LayoutParams goParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        goParams.setMargins(6, 14, 6, 0);
        btnGoAyah.setLayoutParams(goParams);

        pickerBox.addView(tvPickerTitle);
        pickerBox.addView(pickerInputsRow);
        pickerBox.addView(btnGoAyah);
        ScrollView scrollView = new ScrollView(this);
        int maxHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.44);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, maxHeight);
        scrollParams.setMargins(0, 16, 0, 20);
        scrollView.setLayoutParams(scrollParams);

        LinearLayout contentBox = new LinearLayout(this);
        contentBox.setOrientation(LinearLayout.VERTICAL);
        contentBox.setGravity(Gravity.CENTER);

        TextView tvAyah = new TextView(this);
        tvAyah.setText(initialData.get(1));
        tvAyah.setTextColor(Color.parseColor(night ? "#F5F5F5" : "#111111"));
        tvAyah.setTextSize(26);
        tvAyah.setTypeface(quranFont);
        tvAyah.setLineSpacing(20f, 1.3f);
        tvAyah.setGravity(Gravity.CENTER);
        tvAyah.setPadding(12, 14, 12, 18);

        final TextView tvTafsir = new TextView(this);
        tvTafsir.setText("التفسير الميسر:\n" + initialData.get(2));
        tvTafsir.setTextColor(Color.parseColor(night ? "#DCE8E1" : "#222E25"));
        tvTafsir.setTextSize(17);
        tvTafsir.setLineSpacing(10f, 1.15f);
        tvTafsir.setGravity(Gravity.CENTER);
        tvTafsir.setPadding(24, 22, 24, 22);
        GradientDrawable tafsirBg = new GradientDrawable();
        tafsirBg.setColor(Color.parseColor(night ? "#151C18" : "#EFE9D8"));
        tafsirBg.setCornerRadius(20f);
        tafsirBg.setStroke(2, Color.parseColor(night ? "#2D5A44" : "#8FA98B"));
        tvTafsir.setBackground(tafsirBg);
        tvTafsir.setVisibility(View.GONE);
        contentBox.addView(tvAyah);
        contentBox.addView(tvTafsir);
        scrollView.addView(contentBox);

        tvHeader.setOnClickListener(v -> {
            if (pickerBox.getVisibility() == View.GONE) {
                List<String> cur = getFormattedAyah(currentIndex);
                try {
                    int sIdx = Integer.parseInt(cur.get(3)) - 1;
                    if (sIdx >= 0 && sIdx < 114) spinnerSurah.setSelection(sIdx);
                    etAyahNum.setText(cur.get(4));
                } catch (Exception ignored) {}
                pickerBox.setVisibility(View.VISIBLE);
            } else {
                pickerBox.setVisibility(View.GONE);
            }
        });

        btnGoAyah.setOnClickListener(v -> {
            stopAudio();
            int selectedSurah = spinnerSurah.getSelectedItemPosition() + 1;
            int targetAyah = 1;
            try {
                String val = etAyahNum.getText().toString().trim();
                if (!val.isEmpty()) targetAyah = Integer.parseInt(val);
            } catch (Exception ignored) {}
            if (targetAyah < 1) targetAyah = 1;

            currentIndex = findAyahIndex(selectedSurah, targetAyah);
            prefs.edit().putInt("ayah_index", currentIndex).apply();

            List<String> d = getFormattedAyah(currentIndex);
            tvAyahBadgeTop.setText("آيَةُ  ﴿" + d.get(6) + "﴾");
            tvJuzTop.setText(d.get(5));
            tvHeader.setText("❁  " + d.get(0) + " ▾  ❁");
            tvAyah.setText(d.get(1));
            tvTafsir.setText("التفسير الميسر:\n" + d.get(2));
            scrollView.scrollTo(0, 0);
            pickerBox.setVisibility(View.GONE);
            Toast.makeText(this, "تم الانتقال إلى " + d.get(0) + " آية " + d.get(4) + " ✓", Toast.LENGTH_SHORT).show();
        });

        final Button btnTafsir = createStyledButton("التفسير الميسر 📖",
                night ? "#18241E" : "#EFE9D8",
                night ? "#A3C9B5" : "#243D2C", night);
        LinearLayout.LayoutParams tafsirBtnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tafsirBtnParams.setMargins(8, 0, 8, 16);
        btnTafsir.setLayoutParams(tafsirBtnParams);

        btnTafsir.setOnClickListener(v -> {
            isTafsirVisible = !isTafsirVisible;
            tvTafsir.setVisibility(isTafsirVisible ? View.VISIBLE : View.GONE);
            btnTafsir.setText(isTafsirVisible ? "إخفاء التفسير ▲" : "التفسير الميسر 📖");
        });

        final LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER);
        navRow.setPadding(0, 0, 0, 14);

        Button btnPrev = createStyledButton("السابقة",
                night ? "#1B2922" : "#E5ECE2",
                night ? "#D0E3D8" : "#1B2E21", night);
        Button btnNext = createStyledButton("التالية",
                night ? "#1B2922" : "#E5ECE2",
                night ? "#D0E3D8" : "#1B2E21", night);
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        navParams.setMargins(8, 0, 8, 0);
        btnPrev.setLayoutParams(navParams);
        btnNext.setLayoutParams(navParams);

        btnPrev.setOnClickListener(v -> {
            stopAudio();
            currentIndex--;
            List<String> d = getFormattedAyah(currentIndex);
            tvAyahBadgeTop.setText("آيَةُ  ﴿" + d.get(6) + "﴾");
            tvJuzTop.setText(d.get(5));
            tvHeader.setText("❁  " + d.get(0) + " ▾  ❁");
            tvAyah.setText(d.get(1));
            tvTafsir.setText("التفسير الميسر:\n" + d.get(2));
            scrollView.scrollTo(0, 0);
        });
        btnNext.setOnClickListener(v -> {
            stopAudio();
            currentIndex++;
            List<String> d = getFormattedAyah(currentIndex);
            tvAyahBadgeTop.setText("آيَةُ  ﴿" + d.get(6) + "﴾");
            tvJuzTop.setText(d.get(5));
            tvHeader.setText("❁  " + d.get(0) + " ▾  ❁");
            tvAyah.setText(d.get(1));
            tvTafsir.setText("التفسير الميسر:\n" + d.get(2));
            scrollView.scrollTo(0, 0);
        });
        navRow.addView(btnNext);
        navRow.addView(btnPrev);

        final LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER);

        Button btnDone = createStyledButton("قرأتها ✓",
                night ? "#2D5A44" : "#3E5C47",
                "#FFFFFF", night);
        Button btnPostpone = createStyledButton("تأجيل ⏳",
                night ? "#242424" : "#E0D8C3",
                night ? "#CCCCCC" : "#332E24", night);
        LinearLayout.LayoutParams actParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        actParams.setMargins(8, 0, 8, 0);
        btnDone.setLayoutParams(actParams);
        btnPostpone.setLayoutParams(actParams);

        btnDone.setOnClickListener(v -> {
            stopAudio();
            prefs.edit().putInt("ayah_index", currentIndex + 1).apply();
            removePopup();
        });
        btnPostpone.setOnClickListener(v -> {
            stopAudio();
            prefs.edit().putInt("ayah_index", currentIndex).apply();
            removePopup();
        });
        actionRow.addView(btnDone);
        actionRow.addView(btnPostpone);

        btnShareIcon.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(OverlayService.this, btnShareIcon);
            popup.getMenu().add(0, 1, 0, "مشاركة كصورة (الآية فقط) 🖼️");
            popup.getMenu().add(0, 2, 1, "مشاركة كصورة (مع التفسير) 📚");
            popup.getMenu().add(0, 3, 2, "نسخ الآية فقط 📄");
            popup.getMenu().add(0, 4, 3, "نسخ الآية مع التفسير 📝");
            popup.setOnMenuItemClickListener(item -> {
                List<String> d = getFormattedAyah(currentIndex);
                int id = item.getItemId();
                if (id == 1 || id == 2) {
                    final boolean prevTafsirState = isTafsirVisible;
                    final int prevScrollHeight = scrollView.getLayoutParams().height;
                    pickerBox.setVisibility(View.GONE);
                    tvHeader.setText("❁  " + d.get(0) + "  ❁");
                    tvTafsir.setVisibility(id == 2 ? View.VISIBLE : View.GONE);
                    btnAudioIcon.setVisibility(View.INVISIBLE);
                    btnShareIcon.setVisibility(View.INVISIBLE);
                    btnTafsir.setVisibility(View.GONE);
                    navRow.setVisibility(View.GONE);
                    actionRow.setVisibility(View.GONE);

                    scrollView.getLayoutParams().height = LinearLayout.LayoutParams.WRAP_CONTENT;
                    scrollView.requestLayout();
                    card.requestLayout();

                    card.postDelayed(() -> {
                        saveAndShareCardImage(card);
                        scrollView.getLayoutParams().height = prevScrollHeight;
                        scrollView.requestLayout();
                        tvHeader.setText("❁  " + d.get(0) + " ▾  ❁");
                        tvTafsir.setVisibility(prevTafsirState ? View.VISIBLE : View.GONE);
                        btnAudioIcon.setVisibility(View.VISIBLE);
                        btnShareIcon.setVisibility(View.VISIBLE);
                        btnTafsir.setVisibility(View.VISIBLE);
                        navRow.setVisibility(View.VISIBLE);
                        actionRow.setVisibility(View.VISIBLE);
                    }, 250);
                } else if (id == 3) {
                    copyToClipboard(d.get(1) + "\n[" + d.get(0) + " - " + d.get(5) + "]");
                } else if (id == 4) {
                    copyToClipboard(d.get(1) + "\n[" + d.get(0) + " - " + d.get(5) + "]\n\n📖 التفسير الميسر:\n" + d.get(2));
                }
                return true;
            });
            popup.show();
        });

        btnAudioIcon.setOnClickListener(v -> {
            if (isPlayingAudio) {
                stopAudio();
            } else {
                List<String> d = getFormattedAyah(currentIndex);
                playBadrAlTurkiAyah(Integer.parseInt(d.get(3)), Integer.parseInt(d.get(4)), btnAudioIcon);
            }
        });

        card.addView(topMetaRow);
        card.addView(headerRow);
        card.addView(pickerBox);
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
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.CENTER;
        windowManager.addView(overlayView, params);
    }

    private TextView createMiniIcon(String emoji, boolean night) {
        TextView tv = new TextView(this);
        tv.setText(emoji);
        tv.setTextSize(15);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(16, 8, 16, 8);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(night ? "#1B3327" : "#FAF6EB"));
        shape.setCornerRadius(100f);
        shape.setStroke(2, Color.parseColor(night ? "#366950" : "#8FA98B"));
        tv.setBackground(shape);
        return tv;
    }

    private void copyToClipboard(String text) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Ayah", text));
            Toast.makeText(this, "تم النسخ بنجاح ✓", Toast.LENGTH_SHORT).show();
        }
    }

    private void playBadrAlTurkiAyah(int surah, int ayah, final TextView iconView) {
        stopAudio();
        String sStr = String.format(Locale.US, "%03d", surah);
        String aStr = String.format(Locale.US, "%03d", ayah);
        String audioUrl = "https://everyayah.com" + sStr + aStr + ".mp3";
        try {
            iconView.setText("⏳");
            mediaPlayer = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA).build());
            }
            mediaPlayer.setDataSource(audioUrl);
            mediaPlayer.prepareAsync();
            mediaPlayer.setOnPreparedListener(mp -> {
                isPlayingAudio = true;
                iconView.setText("⏹️");
                mp.start();
            });
            mediaPlayer.setOnCompletionListener(mp -> stopAudio());
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                stopAudio();
                Toast.makeText(this, "تعذر تشغيل الصوت، تأكد من الإنترنت", Toast.LENGTH_SHORT).show();
                return true;
            });
        } catch (Exception e) {
            stopAudio();
        }
    }

    private void stopAudio() {
        isPlayingAudio = false;
        if (currentAudioIcon != null) {
            currentAudioIcon.setText("🔊");
        }
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private void saveAndShareCardImage(View view) {
        try {
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            view.draw(canvas);
            Uri imageUri = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, "Ayah_" + System.currentTimeMillis() + ".png");
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Nakhtim");
                imageUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (imageUri != null) {
                    OutputStream out = getContentResolver().openOutputStream(imageUri);
                    if (out != null) {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                        out.close();
                    }
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Nakhtim");
                if (!dir.exists()) dir.mkdirs();
                File file = new File(dir, "Ayah_" + System.currentTimeMillis() + ".png");
                FileOutputStream out = new FileOutputStream(file);
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                out.close();
                imageUri = Uri.fromFile(file);
            }
            if (imageUri != null) {
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("image/png");
                shareIntent.putExtra(Intent.EXTRA_STREAM, imageUri);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                Intent chooser = Intent.createChooser(shareIntent, "مشاركة الآية");
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(chooser);
            }
        } catch (Exception e) {
            Toast.makeText(this, "حدث خطأ أثناء تجهيز الصورة", Toast.LENGTH_SHORT).show();
        }
    }

    private Button createStyledButton(String text, String bgColor, String textColor, boolean night) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor(textColor));
        btn.setTextSize(15);
        btn.setAllCaps(false);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setPadding(16, 18, 16, 18);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(bgColor));
        shape.setCornerRadius(20f);
        shape.setStroke(2, Color.parseColor(night ? "#366950" : "#8FA98B"));
        btn.setBackground(shape);
        return btn;
    }

    private void removePopup() {
        stopAudio();
        if (overlayView != null) {
            windowManager.removeView(overlayView);
            overlayView = null;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopAudio();
        if (unlockReceiver != null) {
            try { unregisterReceiver(unlockReceiver); } catch (Exception ignored) {}
        }
        removePopup();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}