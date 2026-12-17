package com.jarvis.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.WindowManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    static final String HOME = "https://nottikingz25-ux.github.io/Jarvis-ai/";
    static final String HOST = "nottikingz25-ux.github.io";

    WebView web;
    final Handler ui = new Handler(Looper.getMainLooper());
    SpeechRecognizer sr;
    TextToSpeech tts;
    boolean ttsReady = false, loopMode = false, listening = false;
    String nativeJs = "";
    final Runnable restart = () -> { if (loopMode && !listening) startListen(true); };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.addJavascriptInterface(new Bridge(), "JN");
        web.addJavascriptInterface(new WakeBridge(this), "JW");
        web.addJavascriptInterface(new PhoneControls(this), "JP");
        nativeJs = readAsset("native.js");

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                cb.invoke(origin, true, false);
            }
            @Override
            public boolean onJsPrompt(WebView v, String url, String msg, String def, final JsPromptResult r) {
                final EditText e = new EditText(MainActivity.this);
                e.setText(def);
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(msg)
                        .setView(e)
                        .setPositiveButton("OK", (d, w) -> r.confirm(e.getText().toString()))
                        .setNegativeButton("Cancel", (d, w) -> r.cancel())
                        .setOnCancelListener(d -> r.cancel())
                        .show();
                return true;
            }
        });

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return handleUrl(r.getUrl());
            }
            @Override
            public void onPageFinished(WebView v, String url) {
                if (url != null && url.startsWith(HOME)) v.evaluateJavascript(nativeJs, null);
            }
        });

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true;
                tts.setLanguage(Locale.getDefault());
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { js("ttsstart", ""); }
                    @Override public void onDone(String id) { js("ttsend", ""); }
                    @Override public void onError(String id) { js("ttsend", ""); }
                    @Override public void onStop(String id, boolean interrupted) { js("ttsend", ""); }
                });
            }
        });

        requestPermissions(new String[]{
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.SEND_SMS,
                Manifest.permission.ANSWER_PHONE_CALLS,
                "android.permission.POST_NOTIFICATIONS"}, 1);
        CheckIn.schedule(this);
        readCheckIn(getIntent());

        web.loadUrl(HOME);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        readCheckIn(i);
    }

    void readCheckIn(Intent i) {
        if (i == null || !i.getBooleanExtra("checkin", false)) return;
        i.removeExtra("checkin");
        CheckIn.pending = true;
        getSystemService(android.app.NotificationManager.class).cancel(CheckIn.ID);
    }

    boolean handleUrl(Uri u) {
        String sc = u.getScheme();
        if (sc == null) return false;
        if (sc.equals("tel")) {
            boolean ok = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
            startSafe(new Intent(ok ? Intent.ACTION_CALL : Intent.ACTION_DIAL, u));
            return true;
        }
        if ((sc.equals("https") || sc.equals("http")) && HOST.equals(u.getHost())) return false;
        startSafe(new Intent(Intent.ACTION_VIEW, u));
        return true;
    }

    void startSafe(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open that", Toast.LENGTH_SHORT).show();
        }
    }

    String readAsset(String n) {
        try (InputStream in = getAssets().open(n); ByteArrayOutputStream o = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int k;
            while ((k = in.read(buf)) > 0) o.write(buf, 0, k);
            return o.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    void js(String type, String p) {
        final String c = "window.__jn&&window.__jn(" + JSONObject.quote(type) + "," + JSONObject.quote(p) + ")";
        runOnUiThread(() -> web.evaluateJavascript(c, null));
    }

    void startListen(boolean loop) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            js("error", "perm");
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            js("error", "unavail");
            return;
        }
        if (loop && loopMode && listening) return;
        ui.removeCallbacks(restart);
        if (sr == null) {
            sr = SpeechRecognizer.createSpeechRecognizer(this);
            sr.setRecognitionListener(new Listener());
        } else {
            try { sr.cancel(); } catch (Exception e) { }
        }
        loopMode = loop;
        listening = true;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, !loop);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        sr.startListening(i);
    }

    void stopLoop() {
        loopMode = false;
        listening = false;
        ui.removeCallbacks(restart);
        if (sr != null) {
            try { sr.cancel(); } catch (Exception e) { }
        }
    }

    class Listener implements RecognitionListener {
        public void onReadyForSpeech(Bundle b) { if (!loopMode) js("start", ""); }
        public void onBeginningOfSpeech() { }
        public void onRmsChanged(float v) { }
        public void onBufferReceived(byte[] b) { }
        public void onEndOfSpeech() { }
        public void onEvent(int a, Bundle b) { }

        public void onError(int e) {
            listening = false;
            if (loopMode) {
                ui.postDelayed(restart, e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 1200 : 400);
                return;
            }
            js("error", e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ? "perm" : "nospeech");
        }

        public void onResults(Bundle b) {
            listening = false;
            ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            String t = (r != null && !r.isEmpty()) ? r.get(0) : "";
            if (loopMode) {
                if (!t.isEmpty()) js("wakefinal", t);
                ui.postDelayed(restart, 300);
            } else {
                js("final", t);
            }
        }

        public void onPartialResults(Bundle b) {
            if (loopMode) return;
            ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (r != null && !r.isEmpty()) js("partial", r.get(0));
        }
    }

    class Bridge {
        @JavascriptInterface public void listen(boolean loop) { ui.post(() -> startListen(loop)); }
        @JavascriptInterface public boolean consumeCheckIn() {
            if (!CheckIn.pending || !ttsReady) return false;
            CheckIn.pending = false;
            return true;
        }
        @JavascriptInterface public void stopLoop() { ui.post(() -> MainActivity.this.stopLoop()); }
        @JavascriptInterface public void finishListen() {
            ui.post(() -> { if (sr != null && listening && !loopMode) sr.stopListening(); });
        }
        @JavascriptInterface public void speak(String t) {
            ui.post(() -> {
                if (tts == null || !ttsReady) { js("ttsend", ""); return; }
                tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "j" + System.nanoTime());
            });
        }
        @JavascriptInterface public void stopSpeak() { ui.post(() -> { if (tts != null) tts.stop(); }); }
        @JavascriptInterface public void keepAwake(boolean on) {
            ui.post(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
        @JavascriptInterface public String openApp(String name) {
            try {
                Intent q = new Intent(Intent.ACTION_MAIN);
                q.addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> list = getPackageManager().queryIntentActivities(q, 0);
                String n = name.toLowerCase().trim();
                ResolveInfo best = null;
                int bs = 0;
                for (ResolveInfo ri : list) {
                    String l = ri.loadLabel(getPackageManager()).toString().toLowerCase();
                    int sc = l.equals(n) ? 100 : l.startsWith(n) ? 80 : l.contains(n) ? 60 : (n.contains(l) && l.length() > 2) ? 40 : 0;
                    if (sc > bs) { bs = sc; best = ri; }
                }
                if (best == null) return "";
                final Intent li = getPackageManager().getLaunchIntentForPackage(best.activityInfo.packageName);
                if (li == null) return "";
                final String label = best.loadLabel(getPackageManager()).toString();
                ui.post(() -> startSafe(li));
                return label;
            } catch (Exception e) {
                return "";
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sr != null) sr.destroy();
        if (tts != null) tts.shutdown();
        if (web != null) web.destroy();
    }
}
