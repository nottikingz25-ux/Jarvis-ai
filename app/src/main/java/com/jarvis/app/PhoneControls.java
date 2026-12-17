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

    /* Contacts matching a name: exact matches if any, else partial ones */
    @JavascriptInterface public String find(String name) {
        if (!has(Manifest.permission.READ_CONTACTS)) return "perm";
        String n = name.toLowerCase().trim();
        JSONArray exact = new JSONArray(), part = new JSONArray();
        HashSet<String> seen = new HashSet<>();
        try (Cursor c = a.getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
            while (c != null && c.moveToNext()) {
                String d = c.getString(0), num = c.getString(1);
                if (d == null || num == null) continue;
                String l = d.toLowerCase(), digits = num.replaceAll("[^0-9]", "");
                String tail = digits.substring(Math.max(0, digits.length() - 9));
                if (!l.contains(n) || !seen.add(l + tail)) continue;
                JSONObject o = new JSONObject().put("name", d).put("number", num);
                if (l.equals(n)) exact.put(o); else part.put(o);
            }
        } catch (Exception e) { return "[]"; }
        return (exact.length() > 0 ? exact : part).toString();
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
