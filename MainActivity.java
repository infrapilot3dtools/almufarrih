package com.infrapilot.voicetotext;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    static final int APP_VERSION = 11;

    private SharedPreferences prefs;
    private boolean ar = true;
    private boolean dark = false;

    private LinearLayout root, cardDevice, cardOnline, modelRow, crashCard, resultCard, segmentsBox;
    private TextView title, subtitle, hint, tvDevice, tvDeviceDesc, tvOnline, tvOnlineDesc;
    private TextView lblModel, lblLang, status, crashText, crashBtn, crashMsg, crashX, tvTime;
    private TextView btnGo, btnPick, btnCopy, btnShare, themeBtn, langBtn, btnPlay, btnCancelDl;
    private Spinner modelSpinner, langSpinner;
    private ProgressBar progress;
    private SeekBar seekBar;
    private ScrollView scroll;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private File sharedAudio;
    private File currentAudio;
    private long whisperCtx = 0;
    private String loadedModelPath = null;
    private volatile boolean working = false;

    private final List<Seg> segs = new ArrayList<>();
    private final List<TextView> segViews = new ArrayList<>();
    private String fullText = "";
    private MediaPlayer mp;
    private int curSeg = -1;

    static class Seg {
        long t0, t1;
        String text;
        Seg(long a, long b, String s) { t0 = a; t1 = b; text = s; }
    }

    private static String modelFileName(String name) {
        return name.startsWith("http") ? name.substring(name.lastIndexOf('/') + 1) : name;
    }

    private static final String[][] MODELS = {
            {"ggml-tiny.bin",                "سريع (٧٥ م.ب)",          "Fast (75 MB)"},
            {"ggml-base.bin",                "متوازن (١٤٢ م.ب)",        "Balanced (142 MB)"},
            {"ggml-small.bin",               "دقة عالية (٤٦٦ م.ب)",     "High (466 MB)"},
            {"https://huggingface.co/JoaoZaokk/whisper-large-v3-turbo-arabic-dialectal-v2-ggml/resolve/main/ggml-whisper-large-v3-turbo-arabic-dialectal-v2-q5_0.bin", "الأفضل للعربي واللهجات (٥٥٠ م.ب)", "Best for Arabic + dialects (550 MB)"},
    };
    private static final String MODEL_BASE_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/";
    private static final String GOOGLE_URL = "https://www.google.com/speech-api/v2/recognize?output=json&lang=%s&key=AIzaSyBOti4mM-6x9WDnZIjIeyEU21OpBXqWBgw";

    private static final Map<String, String[]> STR = new HashMap<>();
    static {
        STR.put("subtitle",   new String[]{"حوّل أي رسالة صوتية لنص في ثواني", "Turn any voice message into text"});
        STR.put("hint",       new String[]{"من واتساب أو تليجرام: دوس مطولا على الرسالة الصوتية ← مشاركة ← صوت لنص", "In WhatsApp or Telegram: long-press a voice note, Share, Voice to Text"});
        STR.put("onDevice",   new String[]{"على التليفون", "On device"});
        STR.put("onDeviceD",  new String[]{"خصوصية كاملة • يعمل بدون إنترنت", "Fully private • works offline"});
        STR.put("online",     new String[]{"أونلاين", "Online"});
        STR.put("onlineD",    new String[]{"أسرع • الصوت يروح لجوجل", "Fast • audio goes to Google"});
        STR.put("model",      new String[]{"الجودة", "Quality"});
        STR.put("lang",       new String[]{"اللغة", "Language"});
        STR.put("convert",    new String[]{"حوّل لنص", "Transcribe"});
        STR.put("pick",       new String[]{"اختار ملف صوتي", "Choose audio file"});
        STR.put("copy",       new String[]{"نسخ", "Copy"});
        STR.put("share",      new String[]{"مشاركة", "Share"});
        STR.put("copied",     new String[]{"النص اتنسخ", "Copied"});
        STR.put("noAudio",    new String[]{"مفيش ملف صوتي متحدد. شارك رسالة صوتية للتطبيق أو اختار ملف.", "No audio selected. Share a voice note to the app or pick a file."});
        STR.put("stReading",  new String[]{"١/٤ بيقرأ الملف الصوتي...", "1/4 Reading audio file..."});
        STR.put("stDecoding", new String[]{"٢/٤ بيفك تشفير الصوت...", "2/4 Decoding audio..."});
        STR.put("stModel",    new String[]{"٣/٤ بيجهز الموديل...", "3/4 Loading model..."});
        STR.put("stOff",      new String[]{"٤/٤ بيحوّل على التليفون...", "4/4 Transcribing on device..."});
        STR.put("stOn",       new String[]{"٣/٣ بيحوّل أونلاين...", "3/3 Transcribing online..."});
        STR.put("done",       new String[]{"تم التحويل", "Done"});
        STR.put("err",        new String[]{"حصل خطأ", "Error"});
        STR.put("noSpeech",   new String[]{"مفيش كلام واضح اتسمع في الرسالة", "No clear speech detected"});
        STR.put("tooLong",    new String[]{"الرسالة طويلة جدا للوضع ده، جرّب الوضع التاني", "Message too long for this mode, try the other one"});
        STR.put("dl",         new String[]{"بيتم تحميل الموديل (أول مرة بس)...", "Downloading model (first time only)..."});
        STR.put("crashMsg",   new String[]{"المرة اللي فاتت التطبيق قفل بخطأ. انسخ التقرير وابعته عشان يتصلح:", "Last run crashed. Copy this report and send it so it gets fixed:"});
        STR.put("copyReport", new String[]{"نسخ التقرير", "Copy report"});
        STR.put("auto",       new String[]{"تلقائي", "Auto"});
        STR.put("arabic",     new String[]{"عربي", "Arabic"});
        STR.put("secs",       new String[]{" ثانية صوت", "s of audio"});
        STR.put("cancel",     new String[]{"إلغاء التحميل", "Cancel download"});
        STR.put("cancelled",  new String[]{"اتلغى التحميل. اضغط حوّل عشان تكمل من نفس المكان", "Download cancelled. Tap transcribe to resume"});
        STR.put("stResume",   new String[]{"بيكمّل التحميل من ", "Resuming from "});
        STR.put("dlFail",     new String[]{"التحميل وقف كتير. جرّب شبكة أحسن أو اختار موديل أصغر من الجودة", "Download keeps stalling. Try a better network or pick a smaller model"});
        STR.put("browse",     new String[]{"تصفح كل الملفات...", "Browse all files..."});
        STR.put("tapLine",    new String[]{"دوس على أي سطر عشان تسمعه من هناك", "Tap any line to play from there"});
    }

    private String t(String key) {
        String[] v = STR.get(key);
        return v == null ? key : v[ar ? 0 : 1];
    }

    private int cBg, cCard, cText, cSub, cAccent, cAccentSoft, cOnAccent;
    private void loadColors() {
        if (dark) {
            cBg = Color.rgb(11, 18, 32); cCard = Color.rgb(24, 34, 56);
            cText = Color.rgb(232, 236, 244); cSub = Color.rgb(160, 174, 192);
            cAccent = Color.rgb(96, 165, 250); cAccentSoft = Color.rgb(30, 58, 95); cOnAccent = Color.rgb(10, 15, 26);
        } else {
            cBg = Color.rgb(244, 246, 251); cCard = Color.WHITE;
            cText = Color.rgb(17, 24, 39); cSub = Color.rgb(107, 114, 128);
            cAccent = Color.rgb(37, 99, 235); cAccentSoft = Color.rgb(219, 232, 255); cOnAccent = Color.WHITE;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Thread.setDefaultUncaughtExceptionHandler(new CrashHandler(getApplicationContext()));
        prefs = getSharedPreferences("v2t", MODE_PRIVATE);
        ar = prefs.getBoolean("ar", true);
        dark = prefs.getBoolean("dark", false);
        if (!prefs.getBoolean("m4", false)) {
            prefs.edit().putBoolean("m4", true).putInt("model", 3).apply();
        }
        buildUi();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIntent(intent);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable roundRect(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable strokeRect(int fill, int stroke, int widthDp, int radiusDp) {
        GradientDrawable g = roundRect(fill, radiusDp);
        g.setStroke(dp(widthDp), stroke);
        return g;
    }

    private void buildUi() {
        loadColors();
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, dp(14), pad, pad);
        root.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        scroll.addView(root);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        title = new TextView(this);
        title.setText(ar ? "المفرّغ" : "Transcriber");
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        themeBtn = pill("🌙", false);
        langBtn = pill("EN", true);
        header.addView(themeBtn);
        header.addView(langBtn);
        root.addView(header);

        subtitle = new TextView(this);
        subtitle.setTextSize(13);
        subtitle.setPadding(0, dp(2), 0, dp(14));
        root.addView(subtitle);

        cardDevice = engineCard(true);
        cardOnline = engineCard(false);
        root.addView(cardDevice);
        root.addView(cardOnline);

        modelRow = new LinearLayout(this);
        modelRow.setOrientation(LinearLayout.HORIZONTAL);
        modelRow.setGravity(Gravity.CENTER_VERTICAL);
        modelRow.setPadding(0, dp(10), 0, 0);
        lblModel = new TextView(this);
        lblModel.setTextSize(14);
        modelRow.addView(lblModel);
        modelSpinner = new Spinner(this);
        refreshModelSpinner();
        modelRow.addView(modelSpinner, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(modelRow);

        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        langRow.setGravity(Gravity.CENTER_VERTICAL);
        langRow.setPadding(0, dp(4), 0, 0);
        lblLang = new TextView(this);
        lblLang.setTextSize(14);
        langRow.addView(lblLang);
        langSpinner = new Spinner(this);
        langSpinner.setAdapter(themedAdapter(new String[]{t("auto"), t("arabic"), "English"}));
        langRow.addView(langSpinner);
        root.addView(langRow);

        btnPick = pill(t("pick"), false);
        btnPick.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lpPick = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        lpPick.setMargins(0, dp(14), 0, dp(6));
        root.addView(btnPick, lpPick);

        btnGo = pill(t("convert"), true);
        btnGo.setTextSize(16);
        btnGo.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lpGo = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lpGo.setMargins(0, 0, 0, dp(10));
        root.addView(btnGo, lpGo);

        // result card directly under the file button
        resultCard = new LinearLayout(this);
        resultCard.setOrientation(LinearLayout.VERTICAL);
        resultCard.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout playerRow = new LinearLayout(this);
        playerRow.setOrientation(LinearLayout.HORIZONTAL);
        playerRow.setGravity(Gravity.CENTER_VERTICAL);
        btnPlay = pill("▶", true);
        playerRow.addView(btnPlay);
        seekBar = new SeekBar(this);
        playerRow.addView(seekBar, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        tvTime = new TextView(this);
        tvTime.setTextSize(11);
        tvTime.setText("0:00");
        tvTime.setPadding(dp(6), 0, dp(6), 0);
        playerRow.addView(tvTime);
        resultCard.addView(playerRow);

        segmentsBox = new LinearLayout(this);
        segmentsBox.setOrientation(LinearLayout.VERTICAL);
        segmentsBox.setPadding(0, dp(8), 0, dp(4));
        resultCard.addView(segmentsBox);

        LinearLayout outRow = new LinearLayout(this);
        outRow.setOrientation(LinearLayout.HORIZONTAL);
        btnCopy = pill(t("copy"), false);
        btnShare = pill(t("share"), false);
        LinearLayout.LayoutParams lpHalf = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lpHalf.setMargins(dp(4), 0, dp(4), 0);
        outRow.addView(btnCopy, lpHalf);
        outRow.addView(btnShare, new LinearLayout.LayoutParams(0, dp(44), 1f));
        resultCard.addView(outRow);
        root.addView(resultCard);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        root.addView(progress);

        btnCancelDl = pill(t("cancel"), false);
        btnCancelDl.setGravity(Gravity.CENTER);
        btnCancelDl.setVisibility(View.GONE);
        root.addView(btnCancelDl, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)));

        status = new TextView(this);
        status.setTextSize(13);
        status.setPadding(0, dp(6), 0, dp(8));
        root.addView(status);

        crashCard = new LinearLayout(this);
        crashCard.setOrientation(LinearLayout.VERTICAL);
        crashCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout crashHead = new LinearLayout(this);
        crashHead.setOrientation(LinearLayout.HORIZONTAL);
        crashHead.setGravity(Gravity.CENTER_VERTICAL);
        crashMsg = new TextView(this);
        crashMsg.setTextSize(13);
        crashHead.addView(crashMsg, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        crashX = new TextView(this);
        crashX.setText("✕");
        crashX.setTextSize(18);
        crashX.setTypeface(Typeface.DEFAULT_BOLD);
        crashX.setPadding(dp(10), dp(2), dp(2), dp(2));
        crashHead.addView(crashX);
        crashCard.addView(crashHead);
        crashText = new TextView(this);
        crashText.setTextSize(11);
        crashText.setTypeface(Typeface.MONOSPACE);
        crashText.setTextIsSelectable(true);
        crashCard.addView(crashText);
        crashBtn = pill(t("copyReport"), true);
        crashBtn.setGravity(Gravity.CENTER);
        crashCard.addView(crashBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));
        root.addView(crashCard);

        hint = new TextView(this);
        hint.setTextSize(12);
        hint.setPadding(0, dp(14), 0, 0);
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(hint);

        setContentView(scroll);

        btnGo.setOnClickListener(v -> startTranscription());
        btnPick.setOnClickListener(v -> pickFile());
        btnCopy.setOnClickListener(v -> copyText());
        btnShare.setOnClickListener(v -> shareText());
        btnPlay.setOnClickListener(v -> togglePlay());
        crashBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("crash", crashText.getText().toString()));
            Toast.makeText(this, t("copied"), Toast.LENGTH_SHORT).show();
            clearCrash();
            crashCard.setVisibility(View.GONE);
        });
        crashX.setOnClickListener(v -> {
            clearCrash();
            crashCard.setVisibility(View.GONE);
        });
        themeBtn.setOnClickListener(v -> {
            dark = !dark;
            prefs.edit().putBoolean("dark", dark).apply();
            applyTheme();
        });
        langBtn.setOnClickListener(v -> {
            ar = !ar;
            prefs.edit().putBoolean("ar", ar).apply();
            applyTheme();
        });
        cardDevice.setOnClickListener(v -> { prefs.edit().putBoolean("offline", true).apply(); refreshCards(); });
        cardOnline.setOnClickListener(v -> { prefs.edit().putBoolean("offline", false).apply(); refreshCards(); });
        modelSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                int old = prefs.getInt("model", 3);
                if (old != pos) { prefs.edit().putInt("model", pos).apply(); freeWhisper(); }
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        btnCancelDl.setOnClickListener(v -> dlCancel = true);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int pos, boolean fromUser) {
                if (fromUser && mp != null) { mp.seekTo(pos); updateHighlight(pos); }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        refreshTexts();
        refreshCards();
        showCrashIfAny();
    }

    private ArrayAdapter<String> themedAdapter(String[] items) {
        return new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, cv, parent);
                tv.setTextColor(cText);
                tv.setBackgroundColor(Color.TRANSPARENT);
                return tv;
            }
            @Override public View getDropDownView(int pos, View cv, ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(pos, cv, parent);
                tv.setTextColor(cText);
                tv.setBackgroundColor(cCard);
                tv.setPadding(dp(10), dp(10), dp(10), dp(10));
                return tv;
            }
        };
    }

    private TextView pill(String text, boolean primary) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14), dp(8), dp(14), dp(8));
        b.setBackground(roundRect(primary ? cAccent : cAccentSoft, 24));
        b.setTextColor(primary ? cOnAccent : cAccent);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), 0, dp(4), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout engineCard(boolean device) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        card.setLayoutParams(lp);
        TextView name = new TextView(this);
        name.setTextSize(16);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        TextView desc = new TextView(this);
        desc.setTextSize(12);
        card.addView(name);
        card.addView(desc);
        if (device) { tvDevice = name; tvDeviceDesc = desc; }
        else { tvOnline = name; tvOnlineDesc = desc; }
        return card;
    }

    private void refreshModelSpinner() {
        String[] names = new String[MODELS.length];
        for (int i = 0; i < MODELS.length; i++) names[i] = MODELS[i][ar ? 1 : 2];
        modelSpinner.setAdapter(themedAdapter(names));
        modelSpinner.setSelection(prefs.getInt("model", 3));
    }

    private void refreshCards() {
        boolean offline = prefs.getBoolean("offline", true);
        cardDevice.setBackground(strokeRect(cCard, offline ? cAccent : cCard, 2, 16));
        cardOnline.setBackground(strokeRect(cCard, offline ? cCard : cAccent, 2, 16));
        modelRow.setVisibility(offline ? View.VISIBLE : View.GONE);
    }

    private void stylePill(TextView b, boolean primary) {
        b.setBackground(roundRect(primary ? cAccent : cAccentSoft, 24));
        b.setTextColor(primary ? cOnAccent : cAccent);
    }

    private void applyTheme() {
        loadColors();
        stylePill(btnGo, true); stylePill(btnPick, false);
        stylePill(btnCopy, false); stylePill(btnShare, false);
        stylePill(themeBtn, false); stylePill(langBtn, true);
        stylePill(crashBtn, true); stylePill(btnPlay, true); stylePill(btnCancelDl, false);
        refreshModelSpinner();
        langSpinner.setAdapter(themedAdapter(new String[]{t("auto"), t("arabic"), "English"}));
        refreshTexts();
        refreshCards();
        showCrashIfAny();
        updateHighlight(mp != null ? mp.getCurrentPosition() : 0);
    }

    private void refreshTexts() {
        loadColors();
        scroll.setBackgroundColor(cBg);
        root.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        title.setTextColor(cText);
        subtitle.setText(t("subtitle"));
        subtitle.setTextColor(cSub);
        tvDevice.setText(t("onDevice")); tvDevice.setTextColor(cText);
        tvDeviceDesc.setText(t("onDeviceD")); tvDeviceDesc.setTextColor(cSub);
        tvOnline.setText(t("online")); tvOnline.setTextColor(cText);
        tvOnlineDesc.setText(t("onlineD")); tvOnlineDesc.setTextColor(cSub);
        lblModel.setText(t("model") + ": "); lblModel.setTextColor(cText);
        lblLang.setText(t("lang") + ": "); lblLang.setTextColor(cText);
        btnGo.setText(t("convert"));
        btnPick.setText(t("pick"));
        btnCopy.setText(t("copy"));
        btnShare.setText(t("share"));
        themeBtn.setText(dark ? "☀️" : "🌙");
        langBtn.setText(ar ? "EN" : "ع");
        status.setTextColor(cSub);
        tvTime.setTextColor(cSub);
        hint.setText(t("hint"));
        hint.setTextColor(cSub);
        resultCard.setBackground(roundRect(cCard, 16));
        for (TextView tv : segViews) tv.setTextColor(cText);
    }

    private void clearCrash() {
        prefs.edit().remove("crash").remove("crash_ver").apply();
    }

    private void showCrashIfAny() {
        String crash = prefs.getString("crash", null);
        if (crash != null && prefs.getInt("crash_ver", -1) != APP_VERSION) {
            clearCrash();
            crash = null;
        }
        if (crash != null) {
            crashCard.setVisibility(View.VISIBLE);
            crashCard.setBackground(roundRect(dark ? Color.rgb(69, 26, 26) : Color.rgb(254, 226, 226), 16));
            crashText.setText(crash);
            crashMsg.setText(t("crashMsg"));
            crashMsg.setTextColor(dark ? Color.rgb(252, 165, 165) : Color.rgb(153, 27, 27));
            crashX.setTextColor(dark ? Color.rgb(252, 165, 165) : Color.rgb(153, 27, 27));
        } else {
            crashCard.setVisibility(View.GONE);
        }
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = null;
            if (Build.VERSION.SDK_INT >= 33) {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
            } else {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            }
            if (uri == null && intent.getClipData() != null && intent.getClipData().getItemCount() > 0) {
                uri = intent.getClipData().getItemAt(0).getUri();
            }
            if (uri != null) {
                final Uri furi = uri;
                setStatus(t("stReading"));
                new Thread(() -> {
                    try {
                        sharedAudio = copyUriToCache(furi);
                        ui.post(this::startTranscription);
                    } catch (Exception e) {
                        setStatus(t("err") + ": " + e.getMessage());
                    }
                }).start();
            }
        }
    }

    private static final int REQ_PERM = 77;

    private void pickFile() {
        String perm = Build.VERSION.SDK_INT >= 33
                ? "android.permission.READ_MEDIA_AUDIO"
                : "android.permission.READ_EXTERNAL_STORAGE";
        if (checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            showAudioList();
        } else {
            requestPermissions(new String[]{perm}, REQ_PERM);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] perms, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, perms, grantResults);
        if (requestCode == REQ_PERM) {
            if (grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                showAudioList();
            } else {
                systemPicker();
            }
        }
    }

    private void systemPicker() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("audio/*");
        startActivityForResult(i, 42);
    }

    private String shortName(String name) {
        String s = name;
        int dot = s.lastIndexOf('.');
        if (dot > 0) s = s.substring(0, dot);
        s = s.replace('_', ' ').trim();
        if (s.length() > 45) s = s.substring(0, 45) + "…";
        return s;
    }

    private String fmtDur(long secs) {
        return (secs / 60) + ":" + String.format(Locale.US, "%02d", secs % 60);
    }

    private void showAudioList() {
        final List<String> vTitles = new ArrayList<>();
        final List<String> vSubs = new ArrayList<>();
        final List<Uri> vUris = new ArrayList<>();
        final List<String> oTitles = new ArrayList<>();
        final List<String> oSubs = new ArrayList<>();
        final List<Uri> oUris = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String[] proj;
        boolean hasPath = Build.VERSION.SDK_INT >= 29;
        if (hasPath) {
            proj = new String[]{android.provider.MediaStore.Audio.Media._ID,
                    android.provider.MediaStore.Audio.Media.DISPLAY_NAME,
                    android.provider.MediaStore.Audio.Media.DATE_MODIFIED,
                    android.provider.MediaStore.Audio.Media.DURATION,
                    android.provider.MediaStore.Audio.Media.RELATIVE_PATH};
        } else {
            proj = new String[]{android.provider.MediaStore.Audio.Media._ID,
                    android.provider.MediaStore.Audio.Media.DISPLAY_NAME,
                    android.provider.MediaStore.Audio.Media.DATE_MODIFIED,
                    android.provider.MediaStore.Audio.Media.DURATION};
        }
        android.database.Cursor c = getContentResolver().query(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                proj, null, null,
                android.provider.MediaStore.Audio.Media.DATE_MODIFIED + " DESC");
        Locale loc = ar ? new Locale("ar") : Locale.US;
        SimpleDateFormat df = new SimpleDateFormat("d MMM, h:mm a", loc);
        if (c != null) {
            int iId = c.getColumnIndex(android.provider.MediaStore.Audio.Media._ID);
            int iName = c.getColumnIndex(android.provider.MediaStore.Audio.Media.DISPLAY_NAME);
            int iDate = c.getColumnIndex(android.provider.MediaStore.Audio.Media.DATE_MODIFIED);
            int iDur = c.getColumnIndex(android.provider.MediaStore.Audio.Media.DURATION);
            int iPath = hasPath ? c.getColumnIndex(android.provider.MediaStore.Audio.Media.RELATIVE_PATH) : -1;
            while (c.moveToNext()) {
                String name = c.getString(iName);
                if (name == null) continue;
                String key = name.toLowerCase(Locale.US);
                if (seen.contains(key)) continue;
                seen.add(key);
                long id = c.getLong(iId);
                String path = iPath >= 0 ? c.getString(iPath) : "";
                String pl = path == null ? "" : path.toLowerCase(Locale.US);
                long dateMs = c.getLong(iDate) * 1000L;
                long durS = c.getLong(iDur) / 1000;
                Uri u = android.content.ContentUris.withAppendedId(
                        android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
                String when = df.format(new Date(dateMs));
                String dur = durS > 0 ? fmtDur(durS) : "";
                boolean waVoice = (pl.contains("whatsapp") && pl.contains("voice")) || key.startsWith("ptt-");
                boolean tg = pl.contains("telegram");
                boolean waAudio = pl.contains("whatsapp") || key.startsWith("aud-");
                if (waVoice) {
                    vTitles.add(ar ? "🎙 رسالة واتساب صوتية" : "🎙 WhatsApp voice note");
                    vSubs.add(when + (dur.isEmpty() ? "" : " • " + dur));
                    vUris.add(u);
                } else if (tg) {
                    vTitles.add(ar ? "🎙 رسالة تليجرام" : "🎙 Telegram voice");
                    vSubs.add(when + (dur.isEmpty() ? "" : " • " + dur));
                    vUris.add(u);
                } else if (waAudio) {
                    vTitles.add(ar ? "🎵 صوت من واتساب" : "🎵 WhatsApp audio");
                    vSubs.add(shortName(name) + "\n" + when + (dur.isEmpty() ? "" : " • " + dur));
                    vUris.add(u);
                } else {
                    oTitles.add("🎧 " + shortName(name));
                    oSubs.add(when + (dur.isEmpty() ? "" : " • " + dur));
                    oUris.add(u);
                }
            }
            c.close();
        }
        final List<String> allT = new ArrayList<>();
        final List<String> allS = new ArrayList<>();
        final List<Uri> allU = new ArrayList<>();
        for (int i = 0; i < Math.min(15, vTitles.size()); i++) {
            allT.add(vTitles.get(i)); allS.add(vSubs.get(i)); allU.add(vUris.get(i));
        }
        for (int i = 0; i < Math.min(15, oTitles.size()); i++) {
            allT.add(oTitles.get(i)); allS.add(oSubs.get(i)); allU.add(oUris.get(i));
        }
        allT.add("📂 " + t("browse"));
        allS.add("");
        allU.add(null);
        if (allT.size() == 1) {
            systemPicker();
            return;
        }
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, 0, allT) {
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
                row.setPadding(dp(16), dp(9), dp(16), dp(9));
                TextView t1 = new TextView(MainActivity.this);
                t1.setText(allT.get(pos));
                t1.setTextSize(15);
                t1.setTextColor(Color.rgb(17, 24, 39));
                t1.setMaxLines(1);
                t1.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(t1);
                String s = allS.get(pos);
                if (!s.isEmpty()) {
                    TextView t2 = new TextView(MainActivity.this);
                    t2.setText(s);
                    t2.setTextSize(12);
                    t2.setTextColor(Color.rgb(120, 130, 145));
                    t2.setMaxLines(1);
                    t2.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    row.addView(t2);
                }
                return row;
            }
        };
        new android.app.AlertDialog.Builder(this)
                .setTitle(t("pick"))
                .setAdapter(ad, (d, which) -> {
                    Uri u = allU.get(which);
                    if (u == null) {
                        systemPicker();
                        return;
                    }
                    setStatus(t("stReading"));
                    new Thread(() -> {
                        try {
                            sharedAudio = copyUriToCache(u);
                            ui.post(this::startTranscription);
                        } catch (Exception e) {
                            setStatus(t("err") + ": " + e.getMessage());
                        }
                    }).start();
                })
                .setNegativeButton("✕", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 42 && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            setStatus(t("stReading"));
            new Thread(() -> {
                try {
                    sharedAudio = copyUriToCache(uri);
                    ui.post(this::startTranscription);
                } catch (Exception e) {
                    setStatus(t("err") + ": " + e.getMessage());
                }
            }).start();
        }
    }

    private File copyUriToCache(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("no read access");
        File out = new File(getCacheDir(), "shared_audio.bin");
        FileOutputStream fos = new FileOutputStream(out);
        byte[] buf = new byte[65536];
        int r;
        while ((r = in.read(buf)) > 0) fos.write(buf, 0, r);
        fos.close();
        in.close();
        return out;
    }

    private synchronized void startTranscription() {
        if (working) return;
        if (sharedAudio == null || !sharedAudio.exists()) {
            setStatus(t("noAudio"));
            return;
        }
        working = true;
        stopPlayer();
        final boolean offline = prefs.getBoolean("offline", true);
        final int modelIdx = modelSpinner.getSelectedItemPosition();
        final int langIdx = langSpinner.getSelectedItemPosition();
        ui.post(() -> {
            btnGo.setEnabled(false);
            btnGo.setAlpha(0.5f);
            clearResult();
            progress.setVisibility(View.VISIBLE);
            progress.setIndeterminate(true);
        });
        new Thread(() -> {
            android.os.PowerManager.WakeLock wl = null;
            try {
                android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
                wl = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "v2t:work");
                wl.acquire(60 * 60 * 1000L);
            } catch (Exception ignored) {}
            try {
                setStatus(t("stDecoding"));
                float[] pcm = decodeTo16k(sharedAudio);
                if (pcm.length < 1600) throw new Exception(t("noSpeech"));
                if (pcm.length > 16000L * 60 * 20) throw new Exception(t("tooLong"));
                final int secs = pcm.length / 16000;
                List<Seg> outSegs = new ArrayList<>();
                if (offline) {
                    File model = new File(new File(getFilesDir(), "models"), modelFileName(MODELS[modelIdx][0]));
                    if (!model.exists() || model.length() < 1000000) {
                        downloadModel(MODELS[modelIdx][0], model);
                    }
                    setStatus(t("stModel"));
                    long ctx = ensureWhisper(model.getAbsolutePath());
                    if (ctx == 0) throw new Exception("model failed to load");
                    setStatus(t("stOff") + " (" + secs + t("secs") + ")");
                    String wlang = whisperLang(langIdx);
                    String prompt = "ar".equals(wlang) ? "أهلا، إزيك؟ عامل إيه النهارده؟" : "";
                    boolean beam = modelIdx == 2;
                    int actx = Math.min(1500, Math.max(500, secs * 50 + 100));
                    String raw = WhisperJni.transcribe(ctx, pcm, wlang, beam, prompt, actx);
                    outSegs = parseSegs(raw, pcm.length / 16);
                    if (outSegs.isEmpty()) throw new Exception(t("noSpeech"));
                } else {
                    setStatus(t("stOn") + " (" + secs + t("secs") + ")");
                    String text = googleRecognize(pcm, googleLang(langIdx));
                    outSegs.add(new Seg(0, pcm.length / 16, text));
                }
                final List<Seg> done = outSegs;
                final File audioForPlayer = sharedAudio;
                ui.post(() -> {
                    showResult(done, audioForPlayer);
                    setStatus(t("done") + " (" + secs + t("secs") + ") • " + t("tapLine"));
                });
            } catch (Exception e) {
                final String msg = e.getMessage() != null ? e.getMessage() : "unknown";
                ui.post(() -> setStatus(t("err") + ": " + msg));
            } finally {
                if (wl != null) {
                    try { if (wl.isHeld()) wl.release(); } catch (Exception ignored) {}
                }
                working = false;
                ui.post(() -> {
                    btnGo.setEnabled(true);
                    btnGo.setAlpha(1f);
                    progress.setVisibility(View.GONE);
                });
            }
        }).start();
    }

    private List<Seg> parseSegs(String raw, long totalMs) {
        List<Seg> out = new ArrayList<>();
        if (raw == null) return out;
        StringBuilder all = new StringBuilder();
        for (String line : raw.split("\n")) {
            if (line.trim().isEmpty()) continue;
            int p1 = line.indexOf('|');
            int p2 = line.indexOf('|', p1 + 1);
            if (p1 < 0 || p2 < 0) continue;
            try {
                long t0 = Long.parseLong(line.substring(0, p1));
                long t1 = Long.parseLong(line.substring(p1 + 1, p2));
                String txt = line.substring(p2 + 1).trim();
                if (txt.isEmpty()) continue;
                out.add(new Seg(t0, Math.max(t1, t0 + 300), txt));
                if (all.length() > 0) all.append(" ");
                all.append(txt);
            } catch (Exception ignored) {}
        }
        if (out.isEmpty() && all.length() > 0) out.add(new Seg(0, totalMs, all.toString()));
        return out;
    }

    private void clearResult() {
        segs.clear();
        segViews.clear();
        fullText = "";
        curSeg = -1;
        segmentsBox.removeAllViews();
        tvTime.setText("0:00");
        seekBar.setProgress(0);
    }

    private void showResult(List<Seg> newSegs, File audioFile) {
        clearResult();
        segs.addAll(newSegs);
        currentAudio = audioFile;
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < segs.size(); i++) {
            final Seg s = segs.get(i);
            final int idx = i;
            TextView line = new TextView(this);
            line.setText(s.text);
            line.setTextSize(17);
            line.setTextColor(cText);
            line.setTextIsSelectable(true);
            int p = dp(8);
            line.setPadding(p, dp(6), p, dp(6));
            line.setOnClickListener(v -> {
                ensurePlayer();
                if (mp != null) {
                    mp.seekTo((int) s.t0);
                    if (!mp.isPlaying()) startPlay();
                }
            });
            segViews.add(line);
            segmentsBox.addView(line);
            if (all.length() > 0) all.append(" ");
            all.append(s.text);
        }
        fullText = all.toString();
        ensurePlayer();
    }

    private void ensurePlayer() {
        if (mp != null || currentAudio == null) return;
        try {
            mp = new MediaPlayer();
            mp.setDataSource(currentAudio.getAbsolutePath());
            mp.prepare();
            seekBar.setMax(mp.getDuration());
            mp.setOnCompletionListener(m -> stopPlayUi());
        } catch (Exception e) {
            mp = null;
        }
    }

    private void togglePlay() {
        ensurePlayer();
        if (mp == null) return;
        if (mp.isPlaying()) {
            mp.pause();
            stopPlayUi();
        } else {
            startPlay();
        }
    }

    private void startPlay() {
        if (mp == null) return;
        mp.start();
        btnPlay.setText("⏸");
        ui.removeCallbacks(tick);
        ui.postDelayed(tick, 100);
    }

    private void stopPlayUi() {
        btnPlay.setText("▶");
        ui.removeCallbacks(tick);
        updateHighlight(mp != null ? mp.getCurrentPosition() : 0);
    }

    private void stopPlayer() {
        ui.removeCallbacks(tick);
        if (mp != null) {
            try { mp.stop(); } catch (Exception ignored) {}
            mp.release();
            mp = null;
        }
        btnPlay.setText("▶");
        curSeg = -1;
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (mp == null || !mp.isPlaying()) return;
            int pos = mp.getCurrentPosition();
            seekBar.setProgress(pos);
            tvTime.setText(fmtTime(pos));
            updateHighlight(pos);
            ui.postDelayed(this, 120);
        }
    };

    private void updateHighlight(int posMs) {
        int hit = -1;
        for (int i = 0; i < segs.size(); i++) {
            Seg s = segs.get(i);
            if (posMs >= s.t0 && posMs < s.t1) { hit = i; break; }
            if (posMs >= s.t0) hit = i;
        }
        if (hit == curSeg) return;
        curSeg = hit;
        for (int i = 0; i < segViews.size(); i++) {
            segViews.get(i).setBackground(i == hit ? roundRect(cAccentSoft, 10) : null);
        }
    }

    private String fmtTime(int ms) {
        int s = ms / 1000;
        return (s / 60) + ":" + String.format(Locale.US, "%02d", s % 60);
    }

    private String whisperLang(int idx) {
        if (idx == 1) return "ar";
        if (idx == 2) return "en";
        return "auto";
    }

    private String googleLang(int idx) {
        if (idx == 2) return "en-US";
        return "ar-EG";
    }

    private static final Object DL_LOCK = new Object();
    private static String downloadingModel = null;
    private static volatile boolean dlCancel = false;

    private void downloadModel(String name, File dest) throws Exception {
        synchronized (DL_LOCK) {
            while (downloadingModel != null) {
                try { DL_LOCK.wait(3000); } catch (InterruptedException ignored) {}
                if (dest.exists() && dest.length() > 1000000) return;
            }
            downloadingModel = name;
        }
        dlCancel = false;
        ui.post(() -> btnCancelDl.setVisibility(View.VISIBLE));
        try {
            doDownload(name, dest);
        } finally {
            ui.post(() -> btnCancelDl.setVisibility(View.GONE));
            synchronized (DL_LOCK) {
                downloadingModel = null;
                DL_LOCK.notifyAll();
            }
        }
    }

    private void doDownload(String name, File dest) throws Exception {
        if (dest.exists() && dest.length() > 1000000) return;
        dest.getParentFile().mkdirs();
        File tmp = new File(dest.getAbsolutePath() + ".part");
        long expected = -1;
        int stalls = 0;
        boolean resumed = tmp.exists() && tmp.length() > 0;
        while (true) {
            if (dlCancel) throw new Exception(t("cancelled"));
            long done = tmp.exists() ? tmp.length() : 0;
            if (expected > 0 && done >= expected) break;
            String url = name.startsWith("http") ? name : MODEL_BASE_URL + name;
            String saveName = name.startsWith("http") ? name.substring(name.lastIndexOf('/') + 1) : name;
            HttpURLConnection c = openWithRedirects(url, done);
            try {
                int code = c.getResponseCode();
                if (code == 416) {
                    if (expected > 0 && done >= expected) break;
                    tmp.delete();
                    continue;
                }
                if (code != 200 && code != 206) throw new Exception("model download failed (HTTP " + code + ")");
                long len = c.getContentLength();
                expected = (code == 206) ? done + len : len;
                boolean append = code == 206 && done > 0;
                if (!append) done = 0;
                InputStream in = c.getInputStream();
                FileOutputStream fos = new FileOutputStream(tmp, append);
                byte[] buf = new byte[262144];
                int r;
                long lastUpdate = 0;
                final long expF = expected;
                final boolean resumedF = resumed;
                try {
                    while ((r = in.read(buf)) > 0) {
                        if (dlCancel) { fos.close(); in.close(); throw new Exception(t("cancelled")); }
                        fos.write(buf, 0, r);
                        done += r;
                        long now = System.currentTimeMillis();
                        if (now - lastUpdate > 400) {
                            lastUpdate = now;
                            final int pct = expF > 0 ? (int) (done * 100 / expF) : 0;
                            final long mb = done / 1048576;
                            final long totMb = expF / 1048576;
                            ui.post(() -> {
                                progress.setIndeterminate(false);
                                progress.setProgress(pct);
                                status.setText((resumedF ? t("stResume") : t("dl")) + " " + mb + " / " + totMb + " MB (" + pct + "%)");
                            });
                        }
                    }
                } finally {
                    try { fos.close(); } catch (Exception ignored) {}
                }
                in.close();
                if (expected > 0 && done < expected) {
                    stalls++;
                    if (stalls > 60) throw new Exception(t("dlFail"));
                    resumed = true;
                    continue;
                }
                break;
            } catch (java.io.IOException e) {
                stalls++;
                if (stalls > 60) throw new Exception(t("dlFail"));
                resumed = true;
                final long mb = done / 1048576;
                ui.post(() -> status.setText(t("stResume") + mb + " MB..."));
                try { Thread.sleep(2000); } catch (InterruptedException ignored) {}
            } finally {
                c.disconnect();
            }
        }
        if (!tmp.renameTo(dest)) throw new Exception("model save failed");
        ui.post(() -> progress.setIndeterminate(true));
    }

    private HttpURLConnection openWithRedirects(String url, long rangeFrom) throws Exception {
        String cur = url;
        for (int hop = 0; hop < 4; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(cur).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(30000);
            c.setReadTimeout(60000);
            if (rangeFrom > 0) c.setRequestProperty("Range", "bytes=" + rangeFrom + "-");
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new Exception("bad redirect");
                cur = loc;
                continue;
            }
            return c;
        }
        throw new Exception("too many redirects");
    }

    private synchronized long ensureWhisper(String modelPath) {
        if (whisperCtx != 0 && modelPath.equals(loadedModelPath)) return whisperCtx;
        freeWhisper();
        whisperCtx = WhisperJni.init(modelPath);
        loadedModelPath = modelPath;
        return whisperCtx;
    }

    private synchronized void freeWhisper() {
        if (whisperCtx != 0) {
            WhisperJni.freeCtx(whisperCtx);
            whisperCtx = 0;
            loadedModelPath = null;
        }
    }

    @Override
    protected void onPause() {
        if (mp != null && mp.isPlaying()) {
            mp.pause();
            stopPlayUi();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopPlayer();
        freeWhisper();
        super.onDestroy();
    }

    private void copyText() {
        if (fullText.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("transcript", fullText));
        Toast.makeText(this, t("copied"), Toast.LENGTH_SHORT).show();
    }

    private void shareText() {
        if (fullText.isEmpty()) return;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, fullText);
        startActivity(Intent.createChooser(i, t("share")));
    }

    private void setStatus(final String s) {
        ui.post(() -> status.setText(s));
    }

    private float[] decodeTo16k(File f) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        ex.setDataSource(f.getAbsolutePath());
        int track = -1;
        MediaFormat fmt = null;
        String mime = null;
        for (int i = 0; i < ex.getTrackCount(); i++) {
            MediaFormat mf = ex.getTrackFormat(i);
            String m = mf.getString(MediaFormat.KEY_MIME);
            if (m != null && m.startsWith("audio/")) {
                track = i;
                fmt = mf;
                mime = m;
                break;
            }
        }
        if (track < 0) {
            ex.release();
            throw new Exception("no audio track in file");
        }
        ex.selectTrack(track);
        MediaCodec codec = MediaCodec.createDecoderByType(mime);
        codec.configure(fmt, null, null, 0);
        codec.start();
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        ByteArrayOutputStream pcmOut = new ByteArrayOutputStream();
        int sampleRate = 16000;
        int channels = 1;
        boolean inDone = false, outDone = false;
        long startMs = System.currentTimeMillis();
        try {
            while (!outDone) {
                if (System.currentTimeMillis() - startMs > 240000) throw new Exception(t("tooLong"));
                if (!inDone) {
                    int inIdx = codec.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer buf = codec.getInputBuffer(inIdx);
                        int sz = ex.readSampleData(buf, 0);
                        if (sz < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inDone = true;
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sz, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int outIdx = codec.dequeueOutputBuffer(info, 10000);
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    sampleRate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    channels = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                } else if (outIdx >= 0) {
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                    if (info.size > 0) {
                        ByteBuffer ob = codec.getOutputBuffer(outIdx);
                        byte[] chunk = new byte[info.size];
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        ob.get(chunk);
                        pcmOut.write(chunk);
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                }
            }
        } finally {
            codec.stop();
            codec.release();
            ex.release();
        }
        byte[] raw = pcmOut.toByteArray();
        if (raw.length < 4) throw new Exception("no audio decoded");
        int frames = raw.length / 2 / channels;
        float[] mono = new float[frames];
        ByteBuffer bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < frames; i++) {
            float s = 0;
            for (int c = 0; c < channels; c++) s += bb.getShort();
            mono[i] = s / channels / 32768f;
        }
        return resample(mono, sampleRate, 16000);
    }

    private float[] resample(float[] in, int srcRate, int dstRate) {
        if (srcRate == dstRate) return in;
        double ratio = (double) srcRate / dstRate;
        int outLen = (int) (in.length / ratio);
        float[] out = new float[outLen];
        for (int i = 0; i < outLen; i++) {
            double pos = i * ratio;
            int i0 = (int) pos;
            int i1 = Math.min(i0 + 1, in.length - 1);
            double frac = pos - i0;
            out[i] = (float) (in[i0] * (1 - frac) + in[i1] * frac);
        }
        return out;
    }

    private byte[] toLe16(float[] pcm, int start, int end) {
        ByteBuffer bb = ByteBuffer.allocate((end - start) * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = start; i < end; i++) {
            float v = Math.max(-1f, Math.min(1f, pcm[i]));
            bb.putShort((short) (v * 32767f));
        }
        return bb.array();
    }

    private String readAll(InputStream is) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = is.read(buf)) > 0) bos.write(buf, 0, r);
        is.close();
        return bos.toString("UTF-8");
    }

    private String googleRecognize(float[] pcm, String lang) throws Exception {
        int chunkSamples = 30 * 16000;
        StringBuilder sb = new StringBuilder();
        int total = pcm.length;
        for (int start = 0; start < total; start += chunkSamples) {
            int end = Math.min(start + chunkSamples, total);
            byte[] body = toLe16(pcm, start, end);
            HttpURLConnection c = (HttpURLConnection) new URL(String.format(GOOGLE_URL, lang)).openConnection();
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "audio/l16; rate=16000");
            c.setDoOutput(true);
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            OutputStream os = c.getOutputStream();
            os.write(body);
            os.close();
            int code = c.getResponseCode();
            InputStream is = (code == 200) ? c.getInputStream() : c.getErrorStream();
            String resp = readAll(is);
            c.disconnect();
            if (code != 200) throw new Exception("online service refused (HTTP " + code + ")");
            for (String line : resp.split("\n")) {
                line = line.trim();
                if (!line.startsWith("{")) continue;
                try {
                    JSONObject o = new JSONObject(line);
                    JSONArray res = o.optJSONArray("result");
                    if (res != null && res.length() > 0) {
                        JSONArray alt = res.getJSONObject(0).optJSONArray("alternative");
                        if (alt != null && alt.length() > 0) {
                            String tx = alt.getJSONObject(0).optString("transcript", "").trim();
                            if (!tx.isEmpty()) {
                                if (sb.length() > 0) sb.append(" ");
                                sb.append(tx);
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        }
        String out = sb.toString().trim();
        if (out.isEmpty()) throw new Exception(t("noSpeech"));
        return out;
    }

    public static class CrashHandler implements Thread.UncaughtExceptionHandler {
        private final Context app;
        CrashHandler(Context app) { this.app = app.getApplicationContext(); }
        @Override
        public void uncaughtException(Thread thread, Throwable ex) {
            try {
                StringWriter sw = new StringWriter();
                ex.printStackTrace(new PrintWriter(sw));
                String s = sw.toString();
                if (s.length() > 3000) s = s.substring(0, 3000);
                String report = "Voice2Text crash " + new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date())
                        + "\nAndroid " + Build.VERSION.RELEASE + " / " + Build.MODEL + "\n\n" + s;
                app.getSharedPreferences("v2t", Context.MODE_PRIVATE).edit()
                        .putString("crash", report)
                        .putInt("crash_ver", MainActivity.APP_VERSION)
                        .commit();
                FileWriter fw = new FileWriter(new File(app.getFilesDir(), "crash.txt"));
                fw.write(report);
                fw.close();
            } catch (Throwable ignored) {}
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        }
    }
                                                       }
