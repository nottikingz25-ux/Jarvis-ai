package com.jarvis.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.telecom.TelecomManager;
import android.telephony.PhoneNumberUtils;
import android.telephony.SmsManager;
import android.telephony.TelephonyManager;
import android.webkit.JavascriptInterface;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

public class PhoneControls {
    final Activity a;
    PhoneControls(Activity a) { this.a = a; }

    boolean has(String p) { return a.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    static String norm(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.US)
                .replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    /* true if the two words differ by no more than two letters */
    static boolean near(String x, String y) {
        if (x.length() < 3) return x.equals(y);
        int[] p = new int[y.length() + 1];
        for (int j = 0; j <= y.length(); j++) p[j] = j;
        for (int i = 1; i <= x.length(); i++) {
            int[] c = new int[y.length() + 1];
            c[0] = i;
            for (int j = 1; j <= y.length(); j++)
                c[j] = Math.min(Math.min(c[j - 1] + 1, p[j] + 1),
                        p[j - 1] + (x.charAt(i - 1) == y.charAt(j - 1) ? 0 : 1));
            p = c;
        }
        return p[y.length()] <= (x.length() < 5 ? 1 : 2);
    }

    /* Exact matches, else partial ones, else similar-sounding names marked "guess" */
    @JavascriptInterface public String find(String name) {
        if (!has(Manifest.permission.READ_CONTACTS)) {
            a.runOnUiThread(() -> a.requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, 2));
            return "perm";
        }
        String n = norm(name).replaceFirst("^my ", "");
        if (n.isEmpty()) return "[]";
        JSONArray exact = new JSONArray(), part = new JSONArray(), guess = new JSONArray();
        HashSet<String> seen = new HashSet<>();
        try (Cursor c = a.getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
            while (c != null && c.moveToNext()) {
                String d = c.getString(0), num = c.getString(1);
                if (d == null || num == null) continue;
                String l = norm(d), digits = num.replaceAll("[^0-9]", "");
                if (!seen.add(l + digits.substring(Math.max(0, digits.length() - 9)))) continue;
                boolean all = true, close = false;
                for (String w : n.split(" ")) {
                    if (!(" " + l).contains(" " + w)) all = false;
                    for (String x : l.split(" ")) if (near(w, x)) close = true;
                }
                JSONObject o = new JSONObject().put("name", d).put("number", num);
                if (l.equals(n)) exact.put(o);
                else if (all) part.put(o);
                else if (close) guess.put(o.put("guess", true));
            }
        } catch (Exception e) { return "[]"; }
        return (exact.length() > 0 ? exact : part.length() > 0 ? part : guess).toString();
    }

    @JavascriptInterface public String lock() {
        android.app.admin.DevicePolicyManager d = a.getSystemService(android.app.admin.DevicePolicyManager.class);
        android.content.ComponentName me = new android.content.ComponentName(a, Admin.class);
        if (d.isAdminActive(me)) { d.lockNow(); return "ok"; }
        a.runOnUiThread(() -> a.startActivity(new Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, me)));
        return "setup";
    }

    @JavascriptInterface public String powerMenu() {
        if (Power.me != null && Power.me.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)) return "ok";
        a.runOnUiThread(() -> a.startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        return "setup";
    }

    public static class Admin extends android.app.admin.DeviceAdminReceiver { }

    public static class Power extends android.accessibilityservice.AccessibilityService {
        static Power me;
        @Override protected void onServiceConnected() { me = this; }
        @Override public boolean onUnbind(Intent i) { me = null; return false; }
        @Override public void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent e) { }
        @Override public void onInterrupt() { }
    }

    @JavascriptInterface public String sms(String number, String text) {
        if (!has(Manifest.permission.SEND_SMS)) return "perm";
        try {
            SmsManager m = SmsManager.getDefault();
            ArrayList<String> parts = m.divideMessage(text);
            m.sendMultipartTextMessage(number, null, parts, null, null);
            return "ok";
        } catch (Exception e) { return "fail"; }
    }

    /* Opens the WhatsApp chat with the message typed in; the user taps send */
    @JavascriptInterface public String whatsapp(String number, String text) {
        try {
            String country = a.getSystemService(TelephonyManager.class).getSimCountryIso().toUpperCase(Locale.US);
            String full = PhoneNumberUtils.formatNumberToE164(number, country);
            if (full == null && number.trim().startsWith("+")) full = number;
            if (full == null) return "code";
            final Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/"
                    + full.replaceAll("[^0-9]", "") + "?text=" + Uri.encode(text)));
            a.runOnUiThread(() -> {
                try { a.startActivity(i); } catch (Exception e) { }
            });
            return "ok";
        } catch (Exception e) { return "fail"; }
    }

    @JavascriptInterface public String call(String number) {
        final boolean ok = has(Manifest.permission.CALL_PHONE);
        final Intent i = new Intent(ok ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", number, null));
        a.runOnUiThread(() -> { try { a.startActivity(i); } catch (Exception e) { } });
        return ok ? "ok" : "dial";
    }

    @SuppressWarnings("deprecation")
    @JavascriptInterface public String answer() {
        if (!has(Manifest.permission.ANSWER_PHONE_CALLS)) return "perm";
        try { a.getSystemService(TelecomManager.class).acceptRingingCall(); return "ok"; }
        catch (Exception e) { return "fail"; }
    }

    @SuppressWarnings("deprecation")
    @JavascriptInterface public String hangUp() {
        if (!has(Manifest.permission.ANSWER_PHONE_CALLS)) return "perm";
        if (android.os.Build.VERSION.SDK_INT < 28) return "fail";
        try { return a.getSystemService(TelecomManager.class).endCall() ? "ok" : "none"; }
        catch (Exception e) { return "fail"; }
    }

    @JavascriptInterface public String torch(boolean on) {
        try {
            CameraManager cm = a.getSystemService(CameraManager.class);
            for (String id : cm.getCameraIdList()) {
                if (Boolean.TRUE.equals(cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    cm.setTorchMode(id, on);
                    return "ok";
                }
            }
            return "none";
        } catch (Exception e) { return "fail"; }
    }

    /* how: up, down, mute, or set (percent). Changes media, ringtone and notifications */
    @JavascriptInterface public int volume(String how, int percent) {
        AudioManager am = a.getSystemService(AudioManager.class);
        int result = -1;
        int[] streams = {AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING, AudioManager.STREAM_NOTIFICATION};
        for (int s : streams) {
            try {
                int max = am.getStreamMaxVolume(s), v = am.getStreamVolume(s);
                int step = Math.max(1, max / 4);
                if (how.equals("up")) v += step;
                else if (how.equals("down")) v -= step;
                else if (how.equals("mute")) v = 0;
                else v = Math.round(max * percent / 100f);
                /* ringtone stays at 1 or above: going silent needs Do Not Disturb access */
                v = Math.max(s == AudioManager.STREAM_MUSIC ? 0 : 1, Math.min(max, v));
                am.setStreamVolume(s, v, AudioManager.FLAG_SHOW_UI);
                if (result < 0) result = Math.round(100f * am.getStreamVolume(s) / max);
            } catch (Exception e) { }
        }
        return result;
    }
}
