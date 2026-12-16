package com.jarvis.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.RecognitionListener;
import org.vosk.android.SpeechService;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class WakeService extends Service {
    static volatile WakeService inst;
    static volatile String err;
    static final String MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip";
    static final String MODEL_DIR = "vosk-model-small-en-us-0.15";

    volatile Model model;
    volatile boolean loading;
    SpeechService speech;
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable auto = () -> doResume();

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent in, int f, int id) {
        inst = this;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("jv", "Jarvis listening", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("jw", "Jarvis woke up", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "jv")
                .setContentTitle("Jarvis is listening")
                .setContentText("Say Jarvis to wake me")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(pi).setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        else startForeground(1, n);
        resumeListening();
        return START_STICKY;
    }

    void resumeListening() { h.post(() -> { h.removeCallbacks(auto); doResume(); }); }

    void pauseListening() {
        h.post(() -> { stopEngine(); h.removeCallbacks(auto); h.postDelayed(auto, 45000); });
    }

    void doResume() {
        if (speech != null || loading) return;
        if (model == null) { loadModel(); return; }
        startSpeech();
    }

    void loadModel() {
        loading = true;
        new Thread(() -> {
            try {
                File dir = new File(getFilesDir(), MODEL_DIR);
                if (!new File(dir, "ok").exists()) download(dir);
                model = new Model(dir.getAbsolutePath());
                err = null;
            } catch (Exception e) {
                err = "Model: " + e.getMessage();
            }
            h.post(() -> { loading = false; if (model != null) doResume(); });
        }).start();
    }

    void download(File dir) throws IOException {
        File zip = new File(getCacheDir(), "model.zip");
        HttpURLConnection c = (HttpURLConnection) new URL(MODEL_URL).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        byte[] buf = new byte[8192];
        int n;
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(zip)) {
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        File root = getFilesDir();
        String rootPath = root.getCanonicalPath() + File.separator;
        try (ZipInputStream z = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                File f = new File(root, e.getName());
                if (!f.getCanonicalPath().startsWith(rootPath)) continue;
                if (e.isDirectory()) { f.mkdirs(); continue; }
                f.getParentFile().mkdirs();
                try (OutputStream out = new FileOutputStream(f)) {
                    while ((n = z.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
        }
        zip.delete();
        new File(dir, "ok").createNewFile();
    }

    void startSpeech() {
        try {
            Recognizer r = new Recognizer(model, 16000.0f, "[\"jarvis\", \"[unk]\"]");
            speech = new SpeechService(r, 16000.0f);
            speech.startListening(new RecognitionListener() {
                @Override public void onPartialResult(String s) { check(s); }
                @Override public void onResult(String s) { check(s); }
                @Override public void onFinalResult(String s) { }
                @Override public void onError(Exception e) { err = String.valueOf(e.getMessage()); }
                @Override public void onTimeout() { }
            });
            err = null;
        } catch (Exception e) {
            speech = null;
            err = String.valueOf(e.getMessage());
        }
    }

    void check(String s) {
        if (s != null && s.contains("jarvis")) onWake();
    }

    void stopEngine() {
        if (speech != null) {
            try { speech.stop(); } catch (Exception e) { }
            try { speech.shutdown(); } catch (Exception e) { }
            speech = null;
        }
    }

    void onWake() {
        h.post(() -> {
            if (speech == null) return;
            stopEngine();
            try { new ToneGenerator(AudioManager.STREAM_MUSIC, 80).startTone(ToneGenerator.TONE_PROP_BEEP, 150); } catch (Exception e) { }
            WakeBridge.pending = true;
            Intent i = new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            try { startActivity(i); } catch (Exception e) { }
            PendingIntent pi = PendingIntent.getActivity(this, 1, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(this, "jw")
                    .setContentTitle("Jarvis")
                    .setContentText("Tap to talk")
                    .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                    .setContentIntent(pi).setFullScreenIntent(pi, true).setAutoCancel(true).build();
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(2, n);
            h.removeCallbacks(auto);
            h.postDelayed(auto, 45000);
        });
    }

    @Override public void onDestroy() {
        super.onDestroy();
        inst = null;
        h.removeCallbacks(auto);
        stopEngine();
        if (model != null) { try { model.close(); } catch (Exception e) { } }
        stopForeground(true);
    }
}
