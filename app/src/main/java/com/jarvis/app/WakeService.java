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
import ai.picovoice.porcupine.Porcupine;
import ai.picovoice.porcupine.PorcupineManager;

public class WakeService extends Service {
    static volatile WakeService inst;
    static volatile String err;
    PorcupineManager pm;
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
        h.post(() -> { stopPorcupine(); h.removeCallbacks(auto); h.postDelayed(auto, 45000); });
    }

    void doResume() {
        if (pm != null) return;
        String key = getSharedPreferences("jarvis", MODE_PRIVATE).getString("pv", "");
        if (key.isEmpty()) { err = "No key"; stopSelf(); return; }
        try {
            pm = new PorcupineManager.Builder()
                    .setAccessKey(key)
                    .setKeywords(new Porcupine.BuiltInKeyword[]{Porcupine.BuiltInKeyword.JARVIS})
                    .build(getApplicationContext(), idx -> onWake());
            pm.start();
            err = null;
        } catch (Exception e) {
            pm = null;
            err = String.valueOf(e.getMessage());
        }
    }

    void stopPorcupine() {
        if (pm != null) {
            try { pm.stop(); } catch (Exception e) { }
            try { pm.delete(); } catch (Exception e) { }
            pm = null;
        }
    }

    void onWake() {
        h.post(() -> {
            stopPorcupine();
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
        stopPorcupine();
        stopForeground(true);
    }
}
