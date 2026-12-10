package io.github.abhijeet620380.twa;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.SystemClock;
import android.widget.RemoteViews;
import java.net.*;
import java.util.*;

public class NextClassWidget extends AppWidgetProvider {
    static final String DATA = "https://abhijeet620380.github.io/timetable/timetable.json";
    static final String TICK = "io.github.abhijeet620380.twa.TICK";

    @Override public void onReceive(Context ctx, Intent in) {
        final PendingResult res = goAsync();
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            try { refresh(c); } finally { res.finish(); }
        }).start();
    }

    static void refresh(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, NextClassWidget.class));
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent tick = PendingIntent.getBroadcast(c, 0,
                new Intent(c, NextClassWidget.class).setAction(TICK), PendingIntent.FLAG_IMMUTABLE);
        if (ids.length == 0) { am.cancel(tick); return; }

        SharedPreferences p = c.getSharedPreferences("widget", Context.MODE_PRIVATE);
        String json = p.getString("json", null);
        if (json == null || System.currentTimeMillis() - p.getLong("time", 0) > 25 * 60000L) {
            String fresh = download();
            if (fresh != null) {
                json = fresh;
                p.edit().putString("json", json).putLong("time", System.currentTimeMillis()).apply();
            }
        }

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0,
                c.getPackageManager().getLaunchIntentForPackage(c.getPackageName()), PendingIntent.FLAG_IMMUTABLE));
        Logic r = null;
        try { if (json != null) r = Logic.at(json, Calendar.getInstance()); } catch (Exception ignored) { }
        v.setTextViewText(R.id.head, r == null ? "Class Timetable" : r.head);
        v.setTextViewText(R.id.main, r == null ? "Connect to the internet once" : r.main);
        v.setTextViewText(R.id.sub, r == null ? "" : r.sub);
        boolean timed = r != null && r.until > 0;
        v.setViewVisibility(R.id.timer, timed ? android.view.View.VISIBLE : android.view.View.GONE);
        if (timed) {
            v.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + r.until - System.currentTimeMillis(), null, true);
            v.setChronometerCountDown(R.id.timer, true);
            am.setAndAllowWhileIdle(AlarmManager.RTC, r.redraw + 1000, tick);
        } else if (r != null) {
            am.setAndAllowWhileIdle(AlarmManager.RTC, r.redraw, tick);
        }
        mgr.updateAppWidget(ids, v);
    }

    static String download() {
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(DATA + "?t=" + System.currentTimeMillis()).openConnection();
            h.setConnectTimeout(4000);
            h.setReadTimeout(4000);
            if (h.getResponseCode() != 200) return null;
            try (Scanner s = new Scanner(h.getInputStream(), "UTF-8")) {
                String text = s.useDelimiter("\\A").next();
                Logic.at(text, Calendar.getInstance());   // keep only a readable file
                return text;
            }
        } catch (Exception e) {
            return null;
        }
    }
}
