package io.github.abhijeet620380.twa;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.net.*;
import java.util.*;

public class NextClassWidget extends AppWidgetProvider {
    static final String DATA = "https://abhijeet620380.github.io/timetable/timetable.json";
    static final String TICK = "io.github.abhijeet620380.twa.TICK";
    static final int WIDE = 240, TALL = 120;   // dp: below WIDE = tiny layout, from TALL = full layout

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

        PendingIntent open = PendingIntent.getActivity(c, 0,
                c.getPackageManager().getLaunchIntentForPackage(c.getPackageName()), PendingIntent.FLAG_IMMUTABLE);
        Logic r = null;
        try { if (json != null) r = Logic.at(json, Calendar.getInstance()); } catch (Exception ignored) { }

        if (Build.VERSION.SDK_INT >= 31) {
            // Android 12+: the home screen picks the right layout itself while you resize.
            Map<SizeF, RemoteViews> sizes = new HashMap<>();
            sizes.put(new SizeF(40, 40), build(c, R.layout.widget_tiny, r, open));
            sizes.put(new SizeF(WIDE, 40), build(c, R.layout.widget, r, open));
            sizes.put(new SizeF(WIDE, TALL), build(c, R.layout.widget_full, r, open));
            mgr.updateAppWidget(ids, new RemoteViews(sizes));
        } else {
            for (int id : ids) {
                Bundle o = mgr.getAppWidgetOptions(id);
                int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
                int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
                int layout = w == 0 ? R.layout.widget : w < WIDE ? R.layout.widget_tiny : h < TALL ? R.layout.widget : R.layout.widget_full;
                mgr.updateAppWidget(id, build(c, layout, r, open));
            }
        }

        boolean timed = r != null && r.until > 0;
        if (timed) am.setAndAllowWhileIdle(AlarmManager.RTC, r.redraw + 1000, tick);
        else if (r != null) am.setAndAllowWhileIdle(AlarmManager.RTC, r.redraw, tick);
    }

    static RemoteViews build(Context c, int layout, Logic r, PendingIntent open) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        v.setOnClickPendingIntent(R.id.root, open);
        if (r == null) {
            r = new Logic();
            r.nowTitle = r.focusTitle = "CLASS TIMETABLE";
            r.nowName = r.focus = "Open the app once with internet";
            r.nextTitle = "";
        }
        v.setTextViewText(R.id.now_title, r.nowTitle);
        boolean slim = layout == R.layout.widget;
        // Slim strip: teacher goes on the same line as the class, in grey.
        v.setTextViewText(R.id.now_name, slim ? withProf(r.nowName, r.nowProf) : r.nowName);
        v.setTextViewText(R.id.now_prof, r.nowProf);
        v.setTextViewText(R.id.next_title, r.nextTitle);
        v.setTextViewText(R.id.next_name, slim ? withProf(r.nextName, r.nextProf) : r.nextName);
        v.setTextViewText(R.id.next_prof, r.nextProf);
        v.setTextViewText(R.id.focus_title, r.focusTitle);
        v.setTextViewText(R.id.focus, r.focus);
        v.setTextViewText(R.id.timer_label, r.timerLabel);
        if (layout == R.layout.widget_full) {
            v.setViewVisibility(R.id.now_prof, r.nowProf.isEmpty() ? View.GONE : View.VISIBLE);
            v.setViewVisibility(R.id.next_prof, r.nextProf.isEmpty() ? View.GONE : View.VISIBLE);
        }
        boolean timed = r.until > 0;
        v.setViewVisibility(R.id.timer_box, timed ? View.VISIBLE : View.GONE);
        if (timed) {
            v.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + r.until - System.currentTimeMillis(), null, true);
            v.setChronometerCountDown(R.id.timer, true);
        }
        return v;
    }

    /** "AE (EX305)" in bold white + "  Braj Soni" in grey. */
    static CharSequence withProf(String name, String prof) {
        SpannableStringBuilder s = new SpannableStringBuilder(name);
        s.setSpan(new StyleSpan(Typeface.BOLD), 0, name.length(), 0);
        String p = prof.replace("Prof. ", "").replace("Dr. ", "");
        if (!p.isEmpty()) {
            int a = s.length();
            s.append("  ").append(p);
            s.setSpan(new ForegroundColorSpan(0xFF9AA0A6), a, s.length(), 0);
        }
        return s;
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
