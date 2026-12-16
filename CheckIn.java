package com.jarvis.app;

import android.app.*;
import android.content.*;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import java.util.Calendar;

/** Rings every day at 10 pm; tapping it opens Jarvis for the check-in. */
public class CheckIn extends BroadcastReceiver {
    static final String RING = "com.jarvis.app.CHECKIN";
    static final int ID = 2200;
    static volatile boolean pending = false;

    static void schedule(Context c) {
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, 22);
        t.set(Calendar.MINUTE, 0);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DATE, 1);
        PendingIntent ring = PendingIntent.getBroadcast(c, ID,
                new Intent(c, CheckIn.class).setAction(RING),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            c.getSystemService(AlarmManager.class).setAlarmClock(
                    new AlarmManager.AlarmClockInfo(t.getTimeInMillis(), open(c)), ring);
        } catch (SecurityException e) { }
    }

    static PendingIntent open(Context c) {
        Intent i = new Intent(c, MainActivity.class).putExtra("checkin", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, ID, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context c, Intent in) {
        schedule(c); // next one; also restores it after reboot or update
        if (!RING.equals(in.getAction())) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel("checkin", "Daily check-in",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);
        Notification n = new Notification.Builder(c, "checkin")
                .setSmallIcon(R.drawable.ic_foreground)
                .setContentTitle("Jarvis is calling")
                .setContentText("Tap for your 10 pm check-in")
                .setCategory(Notification.CATEGORY_CALL)
                .setContentIntent(open(c))
                .setFullScreenIntent(open(c), true)
                .setAutoCancel(true)
                .setTimeoutAfter(60000)
                .build();
        n.flags |= Notification.FLAG_INSISTENT; // keep ringing
        nm.notify(ID, n);
    }
}
