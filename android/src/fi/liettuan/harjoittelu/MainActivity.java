package fi.liettuan.harjoittelu;

import android.Manifest;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private WebView webView;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private SpeechRecognizer recognizer;
    private boolean recognitionPending = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(new Locale("lt", "LT"));
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(new Locale("fi", "FI"));
                }
                ttsReady = true;
            }
        });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { js("window.__ttsDone && window.__ttsDone(" + JSONObject.quote(id) + ")"); }
            @Override public void onError(String id) { js("window.__ttsDone && window.__ttsDone(" + JSONObject.quote(id) + ")"); }
        });

        webView = new WebView(this);
        webView.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null);
        webView.setBackgroundColor(Color.rgb(20, 83, 45));
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setGeolocationEnabled(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        // Saavutettavuus: kunnioita laitteen fonttikokoasetusta kohtuullisissa rajoissa.
        float fontScale = getResources().getConfiguration().fontScale;
        settings.setTextZoom(Math.max(85, Math.min(130, Math.round(fontScale * 100))));
        // Tietosuoja: sovellus ei tarvitse evästeitä eikä välimuistia.
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        android.webkit.CookieManager.getInstance().setAcceptCookie(false);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                return handleNavigation(request.getUrl());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleNavigation(Uri.parse(url));
            }

            // Vain sovelluksen oma sivu latautuu WebViewissä (JavaScript-silta on
            // käytettävissä vain siellä). Ulkoiset linkit avautuvat selaimeen.
            @Override
            public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
                // WebView-prosessin kaatuminen ei kaada koko sovellusta.
                view.loadUrl("file:///android_asset/index.html");
                return true;
            }

            private boolean handleNavigation(Uri uri) {
                String url = uri.toString();
                if (url.startsWith("file:///android_asset/")) return false;
                if ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) { }
                }
                return true;
            }
        });
        webView.setWebChromeClient(new WebChromeClient());
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html" + deepLinkHash(getIntent()));
        webView.postDelayed(() -> checkForUpdates(false), 4000);
    }

    private String deepLinkHash(Intent intent) {
        try {
            if (intent != null && intent.getData() != null) {
                String host = intent.getData().getHost();
                if (host != null && host.matches("[a-z-]+")) return "#" + host;
            }
        } catch (Exception ignored) { }
        return "";
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String hash = deepLinkHash(intent);
        if (webView != null && !hash.isEmpty()) {
            webView.loadUrl("file:///android_asset/index.html" + hash);
        }
    }

    private void js(String code) {
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(code, null);
        });
    }

    public class Bridge {
        @JavascriptInterface
        public void speak(String text, String lang, double rate, double pitch, String id) {
            runOnUiThread(() -> {
                if (tts == null || !ttsReady) {
                    js("window.__ttsDone && window.__ttsDone(" + JSONObject.quote(id) + ")");
                    return;
                }
                Locale locale = Locale.forLanguageTag(lang == null ? "lt-LT" : lang);
                int result = tts.setLanguage(locale);
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(new Locale("fi", "FI"));
                }
                tts.setSpeechRate((float) Math.max(0.3, Math.min(2.0, rate)));
                tts.setPitch((float) Math.max(0.5, Math.min(2.0, pitch)));
                Bundle params = new Bundle();
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, id);
            });
        }

        @JavascriptInterface
        public void setReminder(boolean enabled, int hour, int minute) {
            getSharedPreferences(ReminderReceiver.PREFS, MODE_PRIVATE).edit()
                    .putBoolean("enabled", enabled)
                    .putInt("hour", Math.max(0, Math.min(23, hour)))
                    .putInt("minute", Math.max(0, Math.min(59, minute)))
                    .apply();
            if (enabled && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 2);
            }
            ReminderReceiver.schedule(MainActivity.this);
        }

        @JavascriptInterface
        public void checkForUpdatesManual() {
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, "Tarkistetaan päivityksiä…", Toast.LENGTH_SHORT).show();
                checkForUpdates(true);
            });
        }

        @JavascriptInterface
        public void cancelSpeak() {
            runOnUiThread(() -> { if (tts != null) tts.stop(); });
        }

        @JavascriptInterface
        public void startRecognition(String lang) {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 23 &&
                        checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    recognitionPending = true;
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 42);
                    return;
                }
                beginRecognition(lang);
            });
        }

        @JavascriptInterface
        public void stopRecognition() {
            runOnUiThread(() -> {
                if (recognizer != null) {
                    try { recognizer.stopListening(); } catch (Exception ignored) { }
                }
            });
        }

        @JavascriptInterface
        public void abortRecognition() {
            runOnUiThread(() -> {
                if (recognizer != null) {
                    try { recognizer.cancel(); } catch (Exception ignored) { }
                }
            });
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 42 && recognitionPending) {
            recognitionPending = false;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                beginRecognition("lt-LT");
            } else {
                js("window.__srError && window.__srError('not-allowed')");
            }
        }
    }

    private void beginRecognition(String lang) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            js("window.__srError && window.__srError('unsupported')");
            return;
        }
        if (recognizer != null) {
            try { recognizer.destroy(); } catch (Exception ignored) { }
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) { }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onError(int error) {
                String code;
                switch (error) {
                    case SpeechRecognizer.ERROR_NO_MATCH:
                    case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: code = "no-speech"; break;
                    case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: code = "not-allowed"; break;
                    case SpeechRecognizer.ERROR_AUDIO: code = "audio-capture"; break;
                    case SpeechRecognizer.ERROR_NETWORK:
                    case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                    case SpeechRecognizer.ERROR_SERVER: code = "network"; break;
                    case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED:
                    case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE: code = "language-not-supported"; break;
                    default: code = "unknown"; break;
                }
                js("window.__srError && window.__srError('" + code + "')");
            }
            @Override public void onResults(Bundle results) { sendResults(results, true); }
            @Override public void onPartialResults(Bundle partialResults) { sendResults(partialResults, false); }
            @Override public void onEvent(int eventType, Bundle params) { }
        });
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fi-FI".equals(lang) ? "fi-FI" : "lt-LT");
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        // Leevin valinta 17.12.2026: pilvitunnistus ensisijaisesti tarkkuuden
        // vuoksi, offline varalla. Palvelu valitsee tavan itse; ilman verkkoa
        // tai pilvimallia se käyttää laitteen offline-mallia, jos sellainen on.
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        try {
            recognizer.startListening(intent);
        } catch (Exception e) {
            js("window.__srError && window.__srError('unknown')");
        }
    }

    private void sendResults(Bundle results, boolean isFinal) {
        ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        JSONArray array = new JSONArray();
        if (matches != null) {
            for (String match : matches) array.put(match);
        }
        js("window.__srResult && window.__srResult(" + array.toString() + "," + isFinal + ")");
        if (isFinal) js("window.__srEnd && window.__srEnd()");
    }

    // --- Sovelluksen sisäinen päivitystarkistus (GitHub Releases) ---

    private void checkForUpdates(boolean manual) {
        SharedPreferences updatePrefs = getSharedPreferences("updates", MODE_PRIVATE);
        long lastCheck = updatePrefs.getLong("lastCheck", 0);
        if (!manual && System.currentTimeMillis() - lastCheck < 24L * 60 * 60 * 1000) return;
        updatePrefs.edit().putLong("lastCheck", System.currentTimeMillis()).apply();
        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(
                        "https://api.github.com/repos/user716253/liettuan-harjoittelu/releases/latest").openConnection();
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                if (conn.getResponseCode() != 200) return;
                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                }
                JSONObject release = new JSONObject(sb.toString());
                String tag = release.optString("tag_name", "");
                String latest = tag.startsWith("v") ? tag.substring(1) : tag;
                String current = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                if (!isNewer(latest, current)) {
                    if (manual) runOnUiThread(() -> Toast.makeText(this,
                            "Sovellus on ajan tasalla (versio " + current + ").",
                            Toast.LENGTH_LONG).show());
                    return;
                }
                SharedPreferences prefs = getSharedPreferences("updates", MODE_PRIVATE);
                if (tag.equals(prefs.getString("skipped", ""))) return;
                String apkUrl = null;
                JSONArray assets = release.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.getJSONObject(i);
                        if (asset.optString("name", "").endsWith(".apk")) {
                            apkUrl = asset.optString("browser_download_url", null);
                            break;
                        }
                    }
                }
                if (apkUrl == null) return;
                Uri apkUri = Uri.parse(apkUrl);
                String host = apkUri.getHost();
                if (!"https".equals(apkUri.getScheme()) || host == null
                        || !(host.equals("github.com") || host.endsWith(".githubusercontent.com"))) return;
                String notes = release.optString("body", "");
                if (notes.length() > 600) notes = notes.substring(0, 600) + "…";
                final String downloadUrl = apkUrl;
                final String message = notes.isEmpty()
                        ? "Versio " + latest + " on saatavilla. Etenemisesi säilyy päivityksessä."
                        : notes;
                runOnUiThread(() -> showUpdateDialog(latest, message, downloadUrl, prefs, tag));
            } catch (Exception ignored) {
                // Ei verkkoyhteyttä tai tarkistus epäonnistui: sovellus toimii normaalisti.
                if (manual) runOnUiThread(() -> Toast.makeText(this,
                        "Päivitystarkistus epäonnistui. Tarkista verkkoyhteys.",
                        Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    // Moderni päivitysilmoitus: tumma pyöristetty kortti, sovelluskuvake,
    // versionumero tunnisteena, vieritettävät julkaisutiedot ja isot
    // pyöristetyt painikkeet, jotta oikea vaihtoehto on helppo osua.
    private void showUpdateDialog(String latest, String message, String downloadUrl,
                                  SharedPreferences prefs, String tag) {
        float density = getResources().getDisplayMetrics().density;
        java.util.function.IntFunction<Integer> dp = v -> Math.round(v * density);
        int pad = dp.apply(24);

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(pad, pad, pad, dp.apply(18));
        android.graphics.drawable.GradientDrawable card =
                new android.graphics.drawable.GradientDrawable();
        card.setColor(Color.rgb(23, 36, 28));
        card.setCornerRadius(dp.apply(28));
        card.setStroke(dp.apply(1), Color.rgb(52, 84, 64));
        layout.setBackground(card);

        // Kuvake ja versionumero
        android.widget.LinearLayout header = new android.widget.LinearLayout(this);
        header.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.ImageView icon = new android.widget.ImageView(this);
        int iconId = getResources().getIdentifier("ic_launcher", "mipmap", getPackageName());
        if (iconId != 0) icon.setImageResource(iconId);
        android.widget.LinearLayout.LayoutParams iconParams =
                new android.widget.LinearLayout.LayoutParams(dp.apply(56), dp.apply(56));
        header.addView(icon, iconParams);

        android.widget.LinearLayout headerText = new android.widget.LinearLayout(this);
        headerText.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.LinearLayout.LayoutParams headerTextParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        headerTextParams.leftMargin = dp.apply(14);
        android.widget.TextView title = new android.widget.TextView(this);
        title.setText("Uusi versio saatavilla");
        title.setTextSize(21);
        title.setTextColor(Color.WHITE);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        headerText.addView(title);
        android.widget.TextView version = new android.widget.TextView(this);
        version.setText("Versio " + latest);
        version.setTextSize(14);
        version.setTextColor(Color.rgb(140, 230, 180));
        version.setTypeface(null, android.graphics.Typeface.BOLD);
        version.setPadding(dp.apply(10), dp.apply(3), dp.apply(10), dp.apply(3));
        android.graphics.drawable.GradientDrawable pill =
                new android.graphics.drawable.GradientDrawable();
        pill.setColor(Color.rgb(31, 122, 77));
        pill.setCornerRadius(dp.apply(20));
        version.setBackground(pill);
        android.widget.LinearLayout.LayoutParams versionParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        versionParams.topMargin = dp.apply(6);
        headerText.addView(version, versionParams);
        header.addView(headerText, headerTextParams);
        layout.addView(header);

        // Julkaisutiedot vieritettävässä paneelissa
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        android.widget.TextView body = new android.widget.TextView(this);
        body.setText(message);
        body.setTextSize(15);
        body.setLineSpacing(0, 1.25f);
        body.setTextColor(Color.rgb(215, 228, 218));
        body.setPadding(dp.apply(16), dp.apply(14), dp.apply(16), dp.apply(14));
        android.graphics.drawable.GradientDrawable panel =
                new android.graphics.drawable.GradientDrawable();
        panel.setColor(Color.rgb(31, 48, 38));
        panel.setCornerRadius(dp.apply(18));
        scroll.setBackground(panel);
        scroll.addView(body);
        android.widget.LinearLayout.LayoutParams scrollParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        scrollParams.topMargin = dp.apply(18);
        scrollParams.bottomMargin = dp.apply(18);
        int maxHeight = dp.apply(260);
        scroll.post(() -> {
            if (scroll.getHeight() > maxHeight) {
                scroll.getLayoutParams().height = maxHeight;
                scroll.requestLayout();
            }
        });
        layout.addView(scroll, scrollParams);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(layout).create();

        android.widget.Button update = new android.widget.Button(this);
        update.setText("Päivitä nyt");
        update.setTextSize(19);
        update.setTypeface(null, android.graphics.Typeface.BOLD);
        update.setMinHeight(dp.apply(64));
        update.setTextColor(Color.WHITE);
        update.setAllCaps(false);
        android.graphics.drawable.GradientDrawable updateBg =
                new android.graphics.drawable.GradientDrawable();
        updateBg.setColor(Color.rgb(34, 160, 90));
        updateBg.setCornerRadius(dp.apply(18));
        update.setBackground(updateBg);
        update.setOnClickListener(v -> {
            dialog.dismiss();
            downloadAndInstall(downloadUrl, latest);
        });
        layout.addView(update);

        android.widget.Button later = new android.widget.Button(this);
        later.setText("Myöhemmin");
        later.setTextSize(17);
        later.setMinHeight(dp.apply(58));
        later.setTextColor(Color.rgb(220, 235, 224));
        later.setAllCaps(false);
        android.graphics.drawable.GradientDrawable laterBg =
                new android.graphics.drawable.GradientDrawable();
        laterBg.setColor(Color.rgb(43, 62, 50));
        laterBg.setCornerRadius(dp.apply(18));
        later.setBackground(laterBg);
        later.setOnClickListener(v -> dialog.dismiss());
        android.widget.LinearLayout.LayoutParams laterParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        laterParams.topMargin = dp.apply(10);
        layout.addView(later, laterParams);

        android.widget.Button skip = new android.widget.Button(this);
        skip.setText("Ohita tämä versio");
        skip.setTextSize(15);
        skip.setMinHeight(dp.apply(48));
        skip.setTextColor(Color.rgb(160, 180, 166));
        skip.setAllCaps(false);
        skip.setBackgroundColor(Color.TRANSPARENT);
        skip.setOnClickListener(v -> {
            prefs.edit().putString("skipped", tag).apply();
            dialog.dismiss();
        });
        android.widget.LinearLayout.LayoutParams skipParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        skipParams.topMargin = dp.apply(4);
        layout.addView(skip, skipParams);

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            android.view.WindowManager.LayoutParams attrs =
                    dialog.getWindow().getAttributes();
            attrs.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
            dialog.getWindow().setAttributes(attrs);
        }
    }

    private boolean isNewer(String latest, String current) {
        try {
            String[] a = latest.split("\\.");
            String[] b = current.split("\\.");
            for (int i = 0; i < Math.max(a.length, b.length); i++) {
                int x = i < a.length ? Integer.parseInt(a[i].replaceAll("[^0-9]", "")) : 0;
                int y = i < b.length ? Integer.parseInt(b[i].replaceAll("[^0-9]", "")) : 0;
                if (x != y) return x > y;
            }
        } catch (Exception ignored) { }
        return false;
    }

    private void downloadAndInstall(String url, String version) {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "Salli ensin asennus tästä sovelluksesta ja paina sitten Päivitä uudelleen.",
                    Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        Toast.makeText(this, "Ladataan päivitystä " + version + "…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                java.io.File out = new java.io.File(getCacheDir(), "paivitys.apk");
                String current = url;
                for (int redirects = 0; redirects < 6; redirects++) {
                    HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
                    conn.setInstanceFollowRedirects(false);
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(60000);
                    int code = conn.getResponseCode();
                    if (code >= 300 && code < 400) {
                        current = conn.getHeaderField("Location");
                        if (current == null) throw new java.io.IOException("Uudelleenohjaus puuttuu");
                        continue;
                    }
                    if (code != 200) throw new java.io.IOException("HTTP " + code);
                    try (java.io.InputStream in = conn.getInputStream();
                         java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = in.read(buffer)) != -1) fos.write(buffer, 0, read);
                    }
                    break;
                }
                if (out.length() < 100000) throw new java.io.IOException("Tiedosto liian pieni");
                runOnUiThread(() -> {
                    Uri uri = Uri.parse("content://" + getPackageName() + ".files/paivitys.apk");
                    Intent install = new Intent(Intent.ACTION_VIEW);
                    install.setDataAndType(uri, "application/vnd.android.package-archive");
                    install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        startActivity(install);
                    } catch (Exception e) {
                        Toast.makeText(this, "Asennusta ei voitu avata: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        "Päivityksen lataus epäonnistui: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (recognizer != null) { try { recognizer.destroy(); } catch (Exception ignored) { } }
        if (webView != null) webView.destroy();
        super.onDestroy();
    }
}
