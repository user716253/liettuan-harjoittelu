package fi.liettuan.harjoittelu;

import android.Manifest;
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
        webView.setBackgroundColor(Color.rgb(20, 83, 45));
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setTextZoom(100);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    private void js(String code) {
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(code, null);
        });
    }

    public class Bridge {
        @JavascriptInterface
        public void speak(String text, String lang, double rate, String id) {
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
                Bundle params = new Bundle();
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, id);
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
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang == null ? "lt-LT" : lang);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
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
