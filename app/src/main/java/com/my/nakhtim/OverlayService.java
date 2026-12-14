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
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class OverlayService extends Service {

    private WindowManager windowManager;
    private View overlayView;
    private BroadcastReceiver unlockReceiver;
    private int currentIndex = 0;
    private boolean isTafsirVisible = false;
    private boolean isShareMenuVisible = false;
    private List<String> quranList = new ArrayList<>();
    private List<String> tafsirList = new ArrayList<>();

    private MediaPlayer mediaPlayer;
    private Handler audioHandler = new Handler(Looper.getMainLooper());
    private Runnable stopAudioRunnable;
    private boolean isPlayingAudio = false;
    private Button currentAudioBtn;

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

    private List<String> getFormattedAyah(int index) {
        if (quranList.isEmpty()) {
            return Arrays.asList("سورة الفاتحة • آية 1", "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "التفسير غير متوفر", "1", "1");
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
            return Arrays.asList("سورة " + sName + " • آية " + parts.get(1).trim(), parts.get(2).trim(), tafsirText, parts.get(0).trim(), parts.get(1).trim());
        }
        return Arrays.asList("آية", raw, tafsirText, "1", "1");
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
        isShareMenuVisible = false;

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(35, 35, 35, 35);
        wrapper.setGravity(Gravity.CENTER);

        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(45, 45, 45, 45);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                Arrays.stream(new int[]{Color.parseColor("#143627"), Color.parseColor("#0B2017")}).toArray()
        );
        bg.setCornerRadius(50f);
        bg.setStroke(3, Color.parseColor("#D4AF37"));
        card.setBackground(bg);

        List<String> initialData = getFormattedAyah(currentIndex);
        TextView tvHeader = new TextView(this);
        tvHeader.setText("۞  " + initialData.get(0) + "  ۞");
        tvHeader.setTextColor(Color.parseColor("#D4AF37"));
        tvHeader.setTextSize(16);
        tvHeader.setTypeface(null, Typeface.BOLD);
        tvHeader.setGravity(Gravity.CENTER);
        tvHeader.setPadding(0, 0, 0, 12);

        LinearLayout toolsRow = new LinearLayout(this);
        toolsRow.setOrientation(LinearLayout.HORIZONTAL);
        toolsRow.setGravity(Gravity.CENTER);
        toolsRow.setPadding(0, 0, 0, 12);

        Button btnAudio = createStyledButton("بدر التركي 🔊", "#1E4D38", "#FFD166");
        Button btnShare = createStyledButton("نسخ / صورة 📋", "#1E4D38", "#B7E4C7");
        currentAudioBtn = btnAudio;

        LinearLayout.LayoutParams toolParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        toolParams.setMargins(8, 0, 8, 0);
        btnAudio.setLayoutParams(toolParams);
        btnShare.setLayoutParams(toolParams);
        toolsRow.addView(btnAudio);
        toolsRow.addView(btnShare);

        LinearLayout shareMenu = new LinearLayout(this);
        shareMenu.setOrientation(LinearLayout.VERTICAL);
        shareMenu.setPadding(16, 16, 16, 16);
        GradientDrawable shareMenuBg = new GradientDrawable();
        shareMenuBg.setColor(Color.parseColor("#081C15"));
        shareMenuBg.setCornerRadius(25f);
        shareMenuBg.setStroke(1, Color.parseColor("#D4AF37"));
        shareMenu.setBackground(shareMenuBg);
        LinearLayout.LayoutParams menuParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        menuParams.setMargins(8, 0, 8, 14);
        shareMenu.setLayoutParams(menuParams);
        shareMenu.setVisibility(View.GONE);

        Button btnCopyAyah = createStyledButton("نسخ الآية فقط 📄", "#173F2E", "#FFFFFF");
        Button btnCopyBoth = createStyledButton("نسخ الآية مع التفسير 📚", "#173F2E", "#FFD166");
        Button btnSaveImg = createStyledButton("حفظ البطاقة كصورة 🖼️", "#D4AF37", "#081C15");

        LinearLayout.LayoutParams optParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        optParams.setMargins(0, 6, 0, 6);
        btnCopyAyah.setLayoutParams(optParams);
        btnCopyBoth.setLayoutParams(optParams);
        btnSaveImg.setLayoutParams(optParams);

        shareMenu.addView(btnCopyAyah);
        shareMenu.addView(btnCopyBoth);
        shareMenu.addView(btnSaveImg);

        btnShare.setOnClickListener(v -> {
            isShareMenuVisible = !isShareMenuVisible;
            shareMenu.setVisibility(isShareMenuVisible ? View.VISIBLE : View.GONE);
        });

        btnCopyAyah.setOnClickListener(v -> {
            List<String> d = getFormattedAyah(currentIndex);
            String text = "﴿" + d.get(1) + "﴾\n[" + d.get(0) + "]";
            copyToClipboard(text);
            shareMenu.setVisibility(View.GONE);
            isShareMenuVisible = false;
        });

        btnCopyBoth.setOnClickListener(v -> {
            List<String> d = getFormattedAyah(currentIndex);
            String text = "﴿" + d.get(1) + "﴾\n[" + d.get(0) + "]\n\n📖 التفسير الميسر:\n" + d.get(2);
            copyToClipboard(text);
            shareMenu.setVisibility(View.GONE);
            isShareMenuVisible = false;
        });

        btnSaveImg.setOnClickListener(v -> {
            shareMenu.setVisibility(View.GONE);
            isShareMenuVisible = false;
            toolsRow.setVisibility(View.GONE);
            card.postDelayed(() -> {
                saveCardAsImage(card);
                toolsRow.setVisibility(View.VISIBLE);
            }, 150);
        });

        btnAudio.setOnClickListener(v -> {
            if (isPlayingAudio) {
                stopAudio();
            } else {
                List<String> d = getFormattedAyah(currentIndex);
                playBadrAlTurkiAyah(Integer.parseInt(d.get(3)), Integer.parseInt(d.get(4)), btnAudio);
            }
        });

        ScrollView scrollView = new ScrollView(this);
        int maxHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.40);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, maxHeight);
        scrollParams.setMargins(0, 8, 0, 20);
        scrollView.setLayoutParams(scrollParams);

        LinearLayout contentBox = new LinearLayout(this);
        contentBox.setOrientation(LinearLayout.VERTICAL);
        contentBox.setGravity(Gravity.CENTER);

        TextView tvAyah = new TextView(this);
        tvAyah.setText(initialData.get(1));
        tvAyah.setTextColor(Color.WHITE);
        tvAyah.setTextSize(23);
        tvAyah.setTypeface(Typeface.SERIF);
        tvAyah.setLineSpacing(14f, 1.15f);
        tvAyah.setGravity(Gravity.CENTER);
        tvAyah.setPadding(10, 10, 10, 20);

        TextView tvTafsir = new TextView(this);
        tvTafsir.setText("التفسير الميسر:\n" + initialData.get(2));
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
        tafsirBtnParams.setMargins(10, 0, 10, 16);
        btnTafsir.setLayoutParams(tafsirBtnParams);

        btnTafsir.setOnClickListener(v -> {
            isTafsirVisible = !isTafsirVisible;
            tvTafsir.setVisibility(isTafsirVisible ? View.VISIBLE : View.GONE);
            btnTafsir.setText(isTafsirVisible ? "إخفاء التفسير ▲" : "التفسير الميسر 📖");
        });

        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER);
        navRow.setPadding(0, 0, 0, 14);

        Button btnPrev = createStyledButton("السابقة", "#1E4D38", "#B7E4C7");
        Button btnNext = createStyledButton("التالية", "#1E4D38", "#B7E4C7");
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        navParams.setMargins(10, 0, 10, 0);
        btnPrev.setLayoutParams(navParams);
        btnNext.setLayoutParams(navParams);

        btnPrev.setOnClickListener(v -> {
            stopAudio();
            currentIndex--;
            List<String> d = getFormattedAyah(currentIndex);
            tvHeader.setText("۞  " + d.get(0) + "  ۞");
            tvAyah.setText(d.get(1));
            tvTafsir.setText("التفسير الميسر:\n" + d.get(2));
            scrollView.scrollTo(0, 0);
        });
        btnNext.setOnClickListener(v -> {
            stopAudio();
            currentIndex++;
            List<String> d = getFormattedAyah(currentIndex);
            tvHeader.setText("۞  " + d.get(0) + "  ۞");
            tvAyah.setText(d.get(1));
            tvTafsir.setText("التفسير الميسر:\n" + d.get(2));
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

        card.addView(tvHeader);
        card.addView(toolsRow);
        card.addView(shareMenu);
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

    private void copyToClipboard(String text) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Ayah", text));
            Toast.makeText(this, "تم النسخ بنجاح ✓", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveCardAsImage(View view) {
        try {
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            view.draw(canvas);

            String fileName = "Ayah_" + System.currentTimeMillis() + ".png";
            OutputStream fos;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Nakhtim");
                Uri imageUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                fos = getContentResolver().openOutputStream(imageUri);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Nakhtim");
                if (!dir.exists()) dir.mkdirs();
                File image = new File(dir, fileName);
                fos = new FileOutputStream(image);
            }
            if (fos != null) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
                fos.close();
                Toast.makeText(this, "تم حفظ البطاقة كصورة في الاستوديو 🖼️", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذر حفظ الصورة: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void playBadrAlTurkiAyah(int surah, int ayah, Button btn) {
        isPlayingAudio = true;
        btn.setText("جاري التحميل... ⏳");

        new Thread(() -> {
            try {
                String surahCode = String.format(Locale.US, "%03d", surah);
                File cacheDir = new File(getFilesDir(), "badr_cache");
                if (!cacheDir.exists()) cacheDir.mkdirs();
                File audioFile = new File(cacheDir, surahCode + ".mp3");
                File timingFile = new File(cacheDir, surahCode + "_timing.json");

                String apiHost = "mp3quran.net";
                String timingUrl = "https://" + apiHost + "/api/v3/ayat_timing?surah=" + surah + "&read=167";

                String timingJsonStr;
                if (timingFile.exists() && timingFile.length() > 10) {
                    timingJsonStr = readLocalFile(timingFile);
                } else {
                    timingJsonStr = downloadString(timingUrl);
                    if (timingJsonStr != null && timingJsonStr.length() > 10) {
                        saveLocalFile(timingFile, timingJsonStr);
                    }
                }

                if (!audioFile.exists() || audioFile.length() < 1000) {
                    String audioHost = "server10.mp3quran.net";
                    String audioUrl = "https://" + audioHost + "/bader/Rewayat-Hafs-A-n-Assem/" + surahCode + ".mp3";
                    downloadBinaryFile(audioUrl, audioFile);
                }

                int startMs = 0;
                int endMs = -1;
                if (timingJsonStr != null) {
                    JSONArray arr = new JSONArray(timingJsonStr);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject obj = arr.getJSONObject(i);
                        if (obj.optInt("ayah") == ayah) {
                            startMs = obj.optInt("start_time", 0);
                            endMs = obj.optInt("end_time", -1);
                            break;
                        }
                    }
                }

                final int fStart = startMs;
                final int fEnd = endMs;

                audioHandler.post(() -> {
                    if (!isPlayingAudio) return;
                    try {
                        if (mediaPlayer != null) {
                            mediaPlayer.release();
                        }
                        mediaPlayer = new MediaPlayer();
                        mediaPlayer.setDataSource(audioFile.getAbsolutePath());
                        mediaPlayer.prepare();
                        if (fStart > 0) mediaPlayer.seekTo(fStart);
                        mediaPlayer.start();
                        btn.setText("إيقاف التلاوة ⏹️");

                        mediaPlayer.setOnCompletionListener(mp -> stopAudio());

                        if (fEnd > fStart) {
                            int duration = fEnd - fStart;
                            stopAudioRunnable = this::stopAudio;
                            audioHandler.postDelayed(stopAudioRunnable, duration);
                        }
                    } catch (Exception ex) {
                        stopAudio();
                        Toast.makeText(OverlayService.this, "تعذر تشغيل الصوت", Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                audioHandler.post(() -> {
                    stopAudio();
                    Toast.makeText(OverlayService.this, "يرجى الاتصال بالإنترنت لسماع السورة لأول مرة", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void stopAudio() {
        isPlayingAudio = false;
        if (stopAudioRunnable != null) {
            audioHandler.removeCallbacks(stopAudioRunnable);
        }
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        if (currentAudioBtn != null) {
            currentAudioBtn.setText("بدر التركي 🔊");
        }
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
        while ((data = in.read()) != -1) {
            out.write(data);
        }
        out.close();
        in.close();
    }

    private void saveLocalFile(File file, String content) throws Exception {
        FileOutputStream out = new FileOutputStream(file);
        out.write(content.getBytes("UTF-8"));
        out.close();
    }

    private String readLocalFile(File file) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) sb.append(line);
        in.close();
        return sb.toString();
    }

    private Button createStyledButton(String text, String bgColor, String textColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextSize(14);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(Color.parseColor(textColor));
        btn.setPadding(16, 18, 16, 18);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(bgColor));
        shape.setCornerRadius(25f);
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
