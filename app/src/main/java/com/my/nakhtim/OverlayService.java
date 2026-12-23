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
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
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
        "١","٢","٣","٤","٥","٦","٧","٨","٩","١٠",
        "١١","١٢","١٣","١٤","١٥","١٦","١٧","١٨","١٩","٢٠",
        "٢١","٢٢","٢٣","٢٤","٢٥","٢٦","٢٧","٢٨","٢٩","٣٠"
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

    private String getJuzName(int surah, int ayah) {
        int juzIdx = 0;
        for (int i = 0; i < juzStarts.length; i++) {
            if (surah > juzStarts[i][0] || (surah == juzStarts[i][0] && ayah >= juzStarts[i][1])) {
                juzIdx = i;
            } else {
                break;
            }
        }
        return juzNames[juzIdx];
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

    private Typeface getQuranTypeface() {
        String[] possibleFonts = {"uthmanic.ttf", "hafs.ttf", "quran.ttf", "amiri.ttf", "fonts/uthmanic.ttf", "fonts/hafs.ttf"};
        for (String fontPath : possibleFonts) {
            try {
                return Typeface.createFromAsset(getAssets(), fontPath);
            } catch (Exception ignored) {}
        }
        return Typeface.DEFAULT;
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
    private String cleanQuranDisplayText(String rawText) {
        return rawText.replace("\u06DF", "")
                      .replace("\u06E0", "")
                      .replace("\u06DE", "")
                      .replace("۞", "")
                      .trim();
    }

    private String[] splitBasmalaAndAyah(String rawText) {
        String trimmed = rawText.trim();
        String plain = trimmed.replaceAll("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]", "")
                              .replace("ٱ", "ا").replace("أ", "ا").replace("إ", "ا");
        if (plain.startsWith("بسم الله الرحمن الرحيم")) {
            String[] words = trimmed.split("\\s+");
            if (words.length > 4) {
                String basmalaPart = words[0] + " " + words[1] + " " + words[2] + " " + words[3];
                StringBuilder restAyah = new StringBuilder();
                for (int i = 4; i < words.length; i++) {
                    if (i > 4) restAyah.append(" ");
                    restAyah.append(words[i]);
                }
                return new String[]{basmalaPart, restAyah.toString()};
            }
        }
        return new String[]{"بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", trimmed};
    }

    private List<String> getFormattedAyah(int index) {
        if (quranList.isEmpty()) {
            return Arrays.asList("سُورَةُ الفاتحة", "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ ﴿١﴾", "التفسير غير متوفر", "1", "1", "", "١", "١");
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
            String sName = (sNum >= 1 && sNum <= 114) ? surahNames.get(sNum - 1) : "";
            String ayahNumRaw = parts.get(1).trim();
            int aNum = 1;
            try { aNum = Integer.parseInt(ayahNumRaw); } catch (Exception ignored) {}
            String ayahNumAr = toArabicDigits(ayahNumRaw);

            String ayahBody = cleanQuranDisplayText(parts.get(2));
            String basmala = "";
            if (aNum == 1 && sNum != 1 && sNum != 9) {
                String[] splitResult = splitBasmalaAndAyah(ayahBody);
                basmala = cleanQuranDisplayText(splitResult[0]);
                ayahBody = cleanQuranDisplayText(splitResult[1]);
            }

            String fullAyahWithEndBadge = ayahBody + " ﴿" + ayahNumAr + "﴾";
            String juzTitle = getJuzName(sNum, aNum);
            return Arrays.asList("سُورَةُ " + sName, fullAyahWithEndBadge, tafsirText, parts.get(0).trim(), ayahNumRaw, basmala, juzTitle, ayahNumAr);
        }
        return Arrays.asList("آية", cleanQuranDisplayText(raw), tafsirText, "1", "1", "", "١", "١");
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
        final SharedPreferences prefs = getSharedPreferences("NakhtimData", MODE_PRIVATE);
        currentIndex = Math.floorMod(prefs.getInt("ayah_index", 0), Math.max(1, quranList.size()));
        isTafsirVisible = false;

        boolean night = isNightTime();
        Typeface quranFont = getQuranTypeface();

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(24, 24, 24, 24);
        wrapper.setGravity(Gravity.CENTER);

        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(28, 30, 28, 32);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                night ? new int[]{Color.parseColor("#181C19"), Color.parseColor("#121513")}
                      : new int[]{Color.parseColor("#F5F3E8"), Color.parseColor("#EFECE0")}
        );
        bg.setCornerRadius(38f);
        bg.setStroke(3, Color.parseColor(night ? "#2D3B32" : "#1F4E36"));
        card.setBackground(bg);

        List<String> initialData = getFormattedAyah(currentIndex);

        // الشريط العلوي: [🔊] (٢٨)  سورة آل عمران ▾  الجزء (٣) [📤]
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(10, 10, 10, 10);
        GradientDrawable headerBanner = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                night ? new int[]{Color.parseColor("#1D2A22"), Color.parseColor("#19241D"), Color.parseColor("#1D2A22")}
                      : new int[]{Color.parseColor("#E5EFE9"), Color.parseColor("#EEF5F0"), Color.parseColor("#E5EFE9")}
        );
        headerBanner.setCornerRadius(24f);
        headerBanner.setStroke(2, Color.parseColor(night ? "#35493D" : "#1F4E36"));
        headerRow.setBackground(headerBanner);

        final TextView btnAudioIcon = createMiniIcon("🔊", night);
        currentAudioIcon = btnAudioIcon;

        final TextView tvAyahTopBadge = new TextView(this);
        tvAyahTopBadge.setText(initialData.get(7));
        tvAyahTopBadge.setTextColor(Color.parseColor(night ? "#FFFFFF" : "#1F4E36"));
        tvAyahTopBadge.setTextSize(21);
        tvAyahTopBadge.setTypeface(Typeface.DEFAULT_BOLD);
        tvAyahTopBadge.setGravity(Gravity.CENTER);
        tvAyahTopBadge.setMinWidth(92);
        tvAyahTopBadge.setMinHeight(92);
        tvAyahTopBadge.setPadding(12, 6, 12, 6);
        GradientDrawable ayahCircle = new GradientDrawable();
        ayahCircle.setColor(Color.parseColor(night ? "#141916" : "#FFFFFF"));
        ayahCircle.setCornerRadius(100f);
        ayahCircle.setStroke(2, Color.parseColor(night ? "#4C6656" : "#1F4E36"));
        tvAyahTopBadge.setBackground(ayahCircle);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        badgeParams.setMargins(8, 0, 4, 0);
        tvAyahTopBadge.setLayoutParams(badgeParams);

        final TextView tvHeader = new TextView(this);
        tvHeader.setText(initialData.get(0) + " ▾");
        tvHeader.setTextColor(Color.parseColor(night ? "#FFFFFF" : "#143627"));
        tvHeader.setTextSize(18);
        tvHeader.setTypeface(quranFont, Typeface.BOLD);
        tvHeader.setGravity(Gravity.CENTER);
        tvHeader.setPadding(4, 0, 4, 0);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tvHeader.setLayoutParams(headerParams);
        final TextView tvAyahLabel = new TextView(this);
        tvAyahLabel.setText("آية");
        tvAyahLabel.setTextColor(Color.parseColor(night ? "#FFFFFF" : "#1F4E36"));
        tvAyahLabel.setTextSize(15);
        tvAyahLabel.setTypeface(Typeface.DEFAULT_BOLD);
        tvAyahLabel.setGravity(Gravity.CENTER);
        tvAyahLabel.setPadding(6, 0, 4, 0);

        final TextView tvJuzLabel = new TextView(this);
        tvJuzLabel.setText("الجزء");
        tvJuzLabel.setTextColor(Color.parseColor(night ? "#FFFFFF" : "#1F4E36"));
        tvJuzLabel.setTextSize(15);
        tvJuzLabel.setTypeface(Typeface.DEFAULT_BOLD);
        tvJuzLabel.setGravity(Gravity.CENTER);
        tvJuzLabel.setPadding(4, 0, 6, 0);

        final TextView tvJuzTop = new TextView(this);
        tvJuzTop.setText(initialData.get(6));
        tvJuzTop.setTextColor(Color.parseColor(night ? "#FFFFFF" : "#1F4E36"));
        tvJuzTop.setTextSize(21);
        tvJuzTop.setTypeface(Typeface.DEFAULT_BOLD);
        tvJuzTop.setGravity(Gravity.CENTER);
        tvJuzTop.setMinWidth(92);
        tvJuzTop.setMinHeight(92);
        tvJuzTop.setPadding(12, 6, 12, 6);
        GradientDrawable juzCircle = new GradientDrawable();
        juzCircle.setColor(Color.parseColor(night ? "#141916" : "#FFFFFF"));
        juzCircle.setCornerRadius(100f);
        juzCircle.setStroke(2, Color.parseColor(night ? "#4C6656" : "#1F4E36"));
        tvJuzTop.setBackground(juzCircle);
        LinearLayout.LayoutParams juzParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        juzParams.setMargins(2, 0, 8, 0);
        tvJuzTop.setLayoutParams(juzParams);

        final TextView btnShareIcon = createMiniIcon("📤", night);

        headerRow.addView(btnAudioIcon);
        headerRow.addView(tvAyahTopBadge);    
            headerRow.addView(tvAyahLabel);

        headerRow.addView(tvHeader);
        headerRow.addView(tvJuzLabel);
        headerRow.addView(tvJuzTop);
        headerRow.addView(btnShareIcon);

        // لوحة اختيار السورة ورقم الآية
        final LinearLayout pickerBox = new LinearLayout(this);
        pickerBox.setOrientation(LinearLayout.VERTICAL);
        pickerBox.setPadding(24, 22, 24, 22);
        GradientDrawable pickerBg = new GradientDrawable();
        pickerBg.setColor(Color.parseColor(night ? "#1D2A22" : "#E5EFE9"));
        pickerBg.setCornerRadius(24f);
        pickerBg.setStroke(2, Color.parseColor(night ? "#35493D" : "#1F4E36"));
        pickerBox.setBackground(pickerBg);
        LinearLayout.LayoutParams pickerBoxParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pickerBoxParams.setMargins(0, 12, 0, 6);
        pickerBox.setLayoutParams(pickerBoxParams);
        pickerBox.setVisibility(View.GONE);

        TextView tvPickerTitle = new TextView(this);
        tvPickerTitle.setText("انتقال سريع إلى سورة وآية:");
        tvPickerTitle.setTextColor(Color.parseColor(night ? "#FFFFFF" : "#1F4E36"));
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
        spinnerBg.setCornerRadius(16f);
        spinnerBg.setStroke(2, Color.parseColor("#1F4E36"));
        spinnerSurah.setBackground(spinnerBg);
        LinearLayout.LayoutParams spParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.6f);
        spParams.setMargins(6, 0, 6, 0);
        spinnerSurah.setLayoutParams(spParams);

        final EditText etAyahNum = new EditText(this);
        etAyahNum.setHint("رقم الآية");
        etAyahNum.setInputType(InputType.TYPE_CLASS_NUMBER);
        etAyahNum.setGravity(Gravity.CENTER);
        etAyahNum.setTextColor(Color.parseColor("#141414"));
        etAyahNum.setHintTextColor(Color.parseColor("#777777"));
        etAyahNum.setTextSize(15);
        etAyahNum.setPadding(12, 16, 12, 16);
        GradientDrawable etBg = new GradientDrawable();
        etBg.setColor(Color.parseColor("#FFFFFF"));
        etBg.setCornerRadius(16f);
        etBg.setStroke(2, Color.parseColor("#1F4E36"));
        etAyahNum.setBackground(etBg);
        LinearLayout.LayoutParams etParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        etParams.setMargins(6, 0, 6, 0);
        etAyahNum.setLayoutParams(etParams);

        pickerInputsRow.addView(spinnerSurah);
        pickerInputsRow.addView(etAyahNum);

        Button btnGoAyah = createStyledButton("انتقال وحفظ الموضع ✓",
                night ? "#234937" : "#1F4E36",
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
        scrollParams.setMargins(0, 14, 0, 18);
        scrollView.setLayoutParams(scrollParams);

        LinearLayout contentBox = new LinearLayout(this);
        contentBox.setOrientation(LinearLayout.VERTICAL);
        contentBox.setGravity(Gravity.CENTER);

        // البسملة المستقلة فوق الآية الأولى بنفس لون الآية تماماً
        final TextView tvBasmala = new TextView(this);
        tvBasmala.setTextColor(Color.parseColor(night ? "#FFFFFF" : "#141414"));
        tvBasmala.setTextSize(23);
        tvBasmala.setTypeface(quranFont);
        tvBasmala.setGravity(Gravity.CENTER);
        tvBasmala.setPadding(10, 4, 10, 14);
        if (initialData.get(5).isEmpty()) {
            tvBasmala.setVisibility(View.GONE);
        } else {
            tvBasmala.setText(initialData.get(5));
            tvBasmala.setVisibility(View.VISIBLE);
        }

        final TextView tvAyah = new TextView(this);
        tvAyah.setText(initialData.get(1));
        tvAyah.setTextColor(Color.parseColor(night ? "#FFFFFF" : "#141414"));
        tvAyah.setTextSize(25);
        tvAyah.setTypeface(quranFont);
        tvAyah.setLineSpacing(18f, 1.25f);
        tvAyah.setGravity(Gravity.CENTER);
        tvAyah.setPadding(12, 6, 12, 18);

        final TextView tvTafsir = new TextView(this);
        tvTafsir.setText("التفسير الميسر:\n" + initialData.get(2));
        tvTafsir.setTextColor(Color.parseColor(night ? "#E8DFC5" : "#2C2416"));
        tvTafsir.setTextSize(17);
        tvTafsir.setLineSpacing(10f, 1.15f);
        tvTafsir.setGravity(Gravity.CENTER);
        tvTafsir.setPadding(24, 22, 24, 22);
        GradientDrawable tafsirBg = new GradientDrawable();
        tafsirBg.setColor(Color.parseColor(night ? "#1D2A22" : "#EAE6D7"));
        tafsirBg.setCornerRadius(22f);
        tafsirBg.setStroke(1, Color.parseColor(night ? "#35493D" : "#BDB7A5"));
        tvTafsir.setBackground(tafsirBg);
        tvTafsir.setVisibility(View.GONE);
        contentBox.addView(tvBasmala);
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
            prefs.edit().putInt("ayah_index", currentIndex).commit();

            List<String> d = getFormattedAyah(currentIndex);
            tvJuzTop.setText(d.get(6));
            tvAyahTopBadge.setText(d.get(7));
            tvHeader.setText(d.get(0) + " ▾");
            if (d.get(5).isEmpty()) {
                tvBasmala.setVisibility(View.GONE);
            } else {
                tvBasmala.setText(d.get(5));
                tvBasmala.setVisibility(View.VISIBLE);
            }
            tvAyah.setText(d.get(1));
            tvTafsir.setText("التفسير الميسر:\n" + d.get(2));
            scrollView.scrollTo(0, 0);
            pickerBox.setVisibility(View.GONE);
            Toast.makeText(this, "تم الحفظ: " + d.get(0) + " (آية " + d.get(7) + ") ✓", Toast.LENGTH_SHORT).show();
        });


        final Button btnTafsir = createStyledButton("التفسير الميسر 📖",
                night ? "#1D2A22" : "#EAE6D7",
                night ? "#FFFFFF" : "#1F4E36", night);
        LinearLayout.LayoutParams tafsirBtnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tafsirBtnParams.setMargins(8, 0, 8, 14);
        btnTafsir.setLayoutParams(tafsirBtnParams);

        btnTafsir.setOnClickListener(v -> {
            isTafsirVisible = !isTafsirVisible;
            tvTafsir.setVisibility(isTafsirVisible ? View.VISIBLE : View.GONE);
            btnTafsir.setText(isTafsirVisible ? "إخفاء التفسير ▲" : "التفسير الميسر 📖");
        });

        final LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER);
        navRow.setPadding(0, 0, 0, 12);

        Button btnPrev = createStyledButton("السابقة",
                night ? "#1D2A22" : "#E5EFE9",
                night ? "#FFFFFF" : "#1F4E36", night);
        Button btnNext = createStyledButton("التالية",
                night ? "#1D2A22" : "#E5EFE9",
                night ? "#FFFFFF" : "#1F4E36", night);
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        navParams.setMargins(8, 0, 8, 0);
        btnPrev.setLayoutParams(navParams);
        btnNext.setLayoutParams(navParams);

        btnPrev.setOnClickListener(v -> {
            stopAudio();
            currentIndex = Math.floorMod(currentIndex - 1, Math.max(1, quranList.size()));
            prefs.edit().putInt("ayah_index", currentIndex).commit();
            List<String> d = getFormattedAyah(currentIndex);
            tvJuzTop.setText(d.get(6));
            tvAyahTopBadge.setText(d.get(7));
            tvHeader.setText(d.get(0) + " ▾");
            if (d.get(5).isEmpty()) {
                tvBasmala.setVisibility(View.GONE);
            } else {
                tvBasmala.setText(d.get(5));
                tvBasmala.setVisibility(View.VISIBLE);
            }
            tvAyah.setText(d.get(1));
            tvTafsir.setText("التفسير الميسر:\n" + d.get(2));
            scrollView.scrollTo(0, 0);
        });

        btnNext.setOnClickListener(v -> {
            stopAudio();
            currentIndex = Math.floorMod(currentIndex + 1, Math.max(1, quranList.size()));
            prefs.edit().putInt("ayah_index", currentIndex).commit();
            List<String> d = getFormattedAyah(currentIndex);
            tvJuzTop.setText(d.get(6));
            tvAyahTopBadge.setText(d.get(7));
            tvHeader.setText(d.get(0) + " ▾");
            if (d.get(5).isEmpty()) {
                tvBasmala.setVisibility(View.GONE);
            } else {
                tvBasmala.setText(d.get(5));
                tvBasmala.setVisibility(View.VISIBLE);
            }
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
                night ? "#234937" : "#1F4E36",
                "#FFFFFF", night);
        Button btnPostpone = createStyledButton("تأجيل ⏳",
                night ? "#232A26" : "#E6DEC8",
                night ? "#D5DDD8" : "#3E3524", night);
        LinearLayout.LayoutParams actParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        actParams.setMargins(8, 0, 8, 0);
        btnDone.setLayoutParams(actParams);
        btnPostpone.setLayoutParams(actParams);

        btnDone.setOnClickListener(v -> {
            stopAudio();
            int nextIdx = Math.floorMod(currentIndex + 1, Math.max(1, quranList.size()));
            prefs.edit().putInt("ayah_index", nextIdx).commit();
            removePopup();
        });
        btnPostpone.setOnClickListener(v -> {
            stopAudio();
            prefs.edit().putInt("ayah_index", currentIndex).commit();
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
                    btnAudioIcon.setVisibility(View.INVISIBLE);
                    btnShareIcon.setVisibility(View.INVISIBLE);
                    tvHeader.setText(d.get(0));
                    tvTafsir.setVisibility(id == 2 ? View.VISIBLE : View.GONE);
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
                        tvHeader.setText(d.get(0) + " ▾");
                        btnAudioIcon.setVisibility(View.VISIBLE);
                        btnShareIcon.setVisibility(View.VISIBLE);
                        tvTafsir.setVisibility(prevTafsirState ? View.VISIBLE : View.GONE);
                        btnTafsir.setVisibility(View.VISIBLE);
                        navRow.setVisibility(View.VISIBLE);
                        actionRow.setVisibility(View.VISIBLE);
                    }, 250);
                } else if (id == 3) {
                    copyToClipboard(d.get(1) + "\n[" + d.get(0) + " - آية " + d.get(7) + "]");
                } else if (id == 4) {
                    copyToClipboard(d.get(1) + "\n[" + d.get(0) + " - آية " + d.get(7) + "]\n\n📖 التفسير الميسر:\n" + d.get(2));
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
        tv.setPadding(18, 8, 18, 8);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(night ? "#181C19" : "#FFFFFF"));
        shape.setCornerRadius(100f);
        shape.setStroke(1, Color.parseColor(night ? "#35493D" : "#1F4E36"));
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

    private void saveAndShareCardImage(View view) {
        try {
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            view.draw(canvas);

            String fileName = "Ayah_" + System.currentTimeMillis() + ".png";
            Uri imageUri = null;
            OutputStream fos = null;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Nakhtim");
                imageUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (imageUri != null) fos = getContentResolver().openOutputStream(imageUri);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Nakhtim");
                if (!dir.exists()) dir.mkdirs();
                File image = new File(dir, fileName);
                fos = new FileOutputStream(image);
                imageUri = Uri.fromFile(image);
            }

            if (fos != null) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
                fos.close();
                Toast.makeText(this, "تم حفظ الصورة صافية في الاستوديو 🖼️", Toast.LENGTH_SHORT).show();

                if (imageUri != null) {
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType("image/png");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, imageUri);
                    shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    Intent chooser = Intent.createChooser(shareIntent, "مشاركة الآية كصورة");
                    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(chooser);
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذر مشاركة الصورة", Toast.LENGTH_SHORT).show();
        }
    }

    private void playBadrAlTurkiAyah(int surah, int ayah, TextView iconView) {
        isPlayingAudio = true;
        iconView.setText("⏳");

        new Thread(() -> {
            try {
                String surahCode = String.format(Locale.US, "%03d", surah);
                String ayahCode = String.format(Locale.US, "%03d", ayah);
                String fileKey = surahCode + ayahCode;

                File cacheDir = new File(getFilesDir(), "yasser_ayat_cache");
                if (!cacheDir.exists()) cacheDir.mkdirs();
                File ayahAudioFile = new File(cacheDir, fileKey + ".mp3");

                if (!ayahAudioFile.exists() || ayahAudioFile.length() < 500) {
                    String host = "everyayah.com";
                    String ayahUrl = "https://" + host + "/data/Yasser_Ad-Dussary_128kbps/" + fileKey + ".mp3";
                    downloadBinaryFile(ayahUrl, ayahAudioFile);
                }

                audioHandler.post(() -> {
                    if (!isPlayingAudio) return;
                    try {
                        if (mediaPlayer != null) mediaPlayer.release();
                        mediaPlayer = new MediaPlayer();
                        mediaPlayer.setDataSource(ayahAudioFile.getAbsolutePath());
                        mediaPlayer.prepare();
                        mediaPlayer.start();
                        iconView.setText("⏹️");

                        mediaPlayer.setOnCompletionListener(mp -> stopAudio());
                    } catch (Exception ex) {
                        stopAudio();
                        Toast.makeText(OverlayService.this, "تعذر تشغيل صوت الآية", Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                audioHandler.post(() -> {
                    stopAudio();
                    Toast.makeText(OverlayService.this, "تأكد من الاتصال بالإنترنت لسماع الآية لأول مرة", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void stopAudio() {
        isPlayingAudio = false;
        audioHandler.removeCallbacksAndMessages(null);
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        if (currentAudioIcon != null) currentAudioIcon.setText("🔊");
    }

    private String downloadString(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) sb.append(line);
        in.close();
        return sb.toString();
    }

    private void downloadBinaryFile(String urlStr, File dest) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        InputStream in = conn.getInputStream();
        FileOutputStream out = new FileOutputStream(dest);
        int data;
        while ((data = in.read()) != -1) out.write(data);
        out.close();
        in.close();
    }

    private void saveLocalFile(File file, String content) throws Exception {
        FileOutputStream out = new FileOutputStream(file);
        out.write(content.getBytes("UTF-8"));
        out.close();
    }

    private String readLocalFile(File file) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(file), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) sb.append(line);
        in.close();
        return sb.toString();
    }

    private Button createStyledButton(String text, String bgColor, String textColor, boolean night) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextSize(14);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(Color.parseColor(textColor));
        btn.setPadding(20, 20, 20, 20);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(bgColor));
        shape.setCornerRadius(25f);
        shape.setStroke(1, Color.parseColor(night ? "#35493D" : "#BDB7A5"));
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
        if (unlockReceiver != null) unregisterReceiver(unlockReceiver);
        removePopup();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}