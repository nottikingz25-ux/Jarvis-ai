package com.jarvis.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.webkit.JavascriptInterface;

public class WakeBridge {
    static volatile boolean pending = false;
    final Activity act;

    WakeBridge(Activity a) { act = a; }

    SharedPreferences sp() { return act.getSharedPreferences("jarvis", Context.MODE_PRIVATE); }

    @JavascriptInterface public String getKey() { return sp().getString("pv", ""); }
    @JavascriptInterface public void setKey(String k) { sp().edit().putString("pv", k == null ? "" : k.trim()).apply(); }
    @JavascriptInterface public boolean consumeWake() { boolean p = pending; pending = false; return p; }
    @JavascriptInterface public String lastError() { String e = WakeService.err; return e == null ? "" : e; }
    @JavascriptInterface public void pause() { WakeService s = WakeService.inst; if (s != null) s.pauseListening(); }
    @JavascriptInterface public void resume() { WakeService s = WakeService.inst; if (s != null) s.resumeListening(); }
    @JavascriptInterface public void stop() { act.stopService(new Intent(act, WakeService.class)); }

    @JavascriptInterface public String start() {
        if (getKey().isEmpty()) return "Add your Picovoice key in the gear first.";
        if (!Settings.canDrawOverlays(act)) {
            go(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + act.getPackageName())));
            return "Allow Display over other apps for Jarvis, then tap HEY again.";
        }
        if (Build.VERSION.SDK_INT >= 33 && act.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            act.runOnUiThread(() -> act.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2));
            return "Allow notifications, then tap HEY again.";
        }
        PowerManager pm = (PowerManager) act.getSystemService(Context.POWER_SERVICE);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(act.getPackageName()) && !sp().getBoolean("asked", false)) {
            sp().edit().putBoolean("asked", true).apply();
            go(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + act.getPackageName())));
        }
        WakeService.err = null;
        act.startForegroundService(new Intent(act, WakeService.class));
        return "ok";
    }

    void go(Intent i) {
        act.runOnUiThread(() -> { try { act.startActivity(i); } catch (Exception e) { } });
    }
}
