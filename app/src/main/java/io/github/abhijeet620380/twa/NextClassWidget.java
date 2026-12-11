package io.github.abhijeet620380.twa;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.net.*;
import java.util.*;

/**
 * Home-screen widget. One widget, seven designs. The design is chosen from the size the student gives it:
 *   1x1  tiny chip          2x1  mini chip          4x1  slim strip
 *   2x2  square tile        4x2  big countdown / now+next cards / clean card (student's choice)
 *   4x3 and taller  today's schedule list
 * The colour theme is chosen on the WidgetConfigActivity screen. Only the countdown ticks live;
 * everything else is redrawn when a class starts or ends (alarm) and every 30 minutes.
 */
public class NextClassWidget extends AppWidgetProvider {
    static final String DATA = "https://abhijeet620380.github.io/timetable/timetable.json";
    static final String TICK = "io.github.abhijeet620380.twa.TICK";         // a class starts or ends
    static final String REFRESH = "io.github.abhijeet620380.twa.REFRESH";   // student tapped Refresh
    static final long MAX_AGE = 15 * 60000L;                                 // download timetable.json again after 15 minutes

    // Size steps in dp. A widget at least this big uses the design below it.
    static final int W_CHIP = 110, W_STRIP = 240, H_TWO = 110, H_THREE = 180;

    @Override public void onReceive(Context ctx, Intent in) {
        final Context c = ctx.getApplicationContext();
        if (AppWidgetManager.ACTION_APPWIDGET_DELETED.equals(in.getAction())) {
            // forget the colour of a widget that was removed
            int id = in.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            c.getSharedPreferences("widget", Context.MODE_PRIVATE).edit().remove("theme_" + id).remove("style_" + id).apply();
            return;
        }
        final PendingResult res = goAsync();
        final boolean force = REFRESH.equals(in.getAction());              // Refresh tapped: always download
        new Thread(() -> {
            try { refresh(c, force); } finally { res.finish(); }
        }).start();
    }

    static void refresh(Context c, boolean force) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, NextClassWidget.class));
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);   // works on every Android version
        PendingIntent tick = PendingIntent.getBroadcast(c, 0,
                new Intent(c, NextClassWidget.class).setAction(TICK), PendingIntent.FLAG_IMMUTABLE);
        if (ids.length == 0) { am.cancel(tick); return; }

        SharedPreferences p = c.getSharedPreferences("widget", Context.MODE_PRIVATE);
        String json = p.getString("json", null);
        if (force || json == null || System.currentTimeMillis() - p.getLong("time", 0) > MAX_AGE) {
            String fresh = download();
            if (fresh != null) {
                json = fresh;
                p.edit().putString("json", json).putLong("time", System.currentTimeMillis()).apply();
            }
        }

        Intent launch = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent open = PendingIntent.getActivity(c, 0, launch != null ? launch : new Intent(), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent refreshTap = PendingIntent.getBroadcast(c, 1,
                new Intent(c, NextClassWidget.class).setAction(REFRESH), PendingIntent.FLAG_IMMUTABLE);
        Logic r = null;
        try { if (json != null) r = Logic.at(json, Calendar.getInstance()); } catch (Exception ignored) { }

        for (int id : ids) {
            String theme = p.getString("theme_" + id, "auto");
            String style = p.getString("style_" + id, "big");
            WidgetTheme.Palette pal = WidgetTheme.resolve(c, theme, r == null ? "" : r.focus);
            if (Build.VERSION.SDK_INT >= 31) {
                // Android 12+: the home screen picks the right design itself while you resize.
                Map<SizeF, RemoteViews> sizes = new HashMap<>();
                sizes.put(new SizeF(40, 40), build(c, R.layout.widget_tiny, r, pal, open, refreshTap));
                sizes.put(new SizeF(W_CHIP, 40), build(c, R.layout.widget_chip, r, pal, open, refreshTap));
                sizes.put(new SizeF(W_STRIP, 40), build(c, R.layout.widget, r, pal, open, refreshTap));
                sizes.put(new SizeF(40, H_TWO), build(c, R.layout.widget_square, r, pal, open, refreshTap));
                sizes.put(new SizeF(W_CHIP, H_TWO), build(c, R.layout.widget_square, r, pal, open, refreshTap));
                sizes.put(new SizeF(W_STRIP, H_TWO), build(c, bigLayout(style), r, pal, open, refreshTap));
                sizes.put(new SizeF(W_STRIP, H_THREE), build(c, R.layout.widget_list, r, pal, open, refreshTap));
                mgr.updateAppWidget(id, new RemoteViews(sizes));
            } else {
                Bundle o = mgr.getAppWidgetOptions(id);
                int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
                int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
                mgr.updateAppWidget(id, build(c, layoutFor(w, h, style), r, pal, open, refreshTap));
            }
        }

        // Wake the phone just after the next class change. If the timetable could not be read
        // (for example no internet yet), try again in 10 minutes instead of waiting for Android's 30-minute timer.
        long when = r == null ? System.currentTimeMillis() + 10 * 60000L : r.until > 0 ? r.redraw + 1000 : r.redraw;
        if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, tick);
        else am.set(AlarmManager.RTC_WAKEUP, when, tick);
    }

    static int bigLayout(String style) {
        return "cards".equals(style) ? R.layout.widget_cards : "clean".equals(style) ? R.layout.widget_clean : R.layout.widget_big;
    }

    /** Android 11 and older: pick the design from the widget's size in dp. */
    static int layoutFor(int w, int h, String style) {
        if (w == 0) return R.layout.widget;                               // size not known yet
        if (w < W_CHIP) return h < H_TWO ? R.layout.widget_tiny : R.layout.widget_square;
        if (w < W_STRIP) return h < H_TWO ? R.layout.widget_chip : R.layout.widget_square;
        if (h < H_TWO) return R.layout.widget;
        return h < H_THREE ? bigLayout(style) : R.layout.widget_list;
    }

    // ids of the text views, grouped by the colour role they get
    static final int[] NAMES = {R.id.now_name, R.id.next_name, R.id.focus, R.id.head_title,
            R.id.rn1, R.id.rn2, R.id.rn3, R.id.rn4, R.id.rn5, R.id.rn6};
    static final int[] SUBS = {R.id.now_prof, R.id.next_prof, R.id.head_sub, R.id.refresh,
            R.id.rp1, R.id.rp2, R.id.rp3, R.id.rp4, R.id.rp5, R.id.rp6,
            R.id.rt1, R.id.rt2, R.id.rt3, R.id.rt4, R.id.rt5, R.id.rt6};
    static final int[] ROW = {R.id.r1, R.id.r2, R.id.r3, R.id.r4, R.id.r5, R.id.r6};
    static final int[] RT = {R.id.rt1, R.id.rt2, R.id.rt3, R.id.rt4, R.id.rt5, R.id.rt6};
    static final int[] RN = {R.id.rn1, R.id.rn2, R.id.rn3, R.id.rn4, R.id.rn5, R.id.rn6};
    static final int[] RP = {R.id.rp1, R.id.rp2, R.id.rp3, R.id.rp4, R.id.rp5, R.id.rp6};
    static final int[] RC = {R.id.rc1, R.id.rc2, R.id.rc3, R.id.rc4, R.id.rc5, R.id.rc6};

    static RemoteViews build(Context c, int layout, Logic r, WidgetTheme.Palette pal, PendingIntent open, PendingIntent refreshTap) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        v.setOnClickPendingIntent(R.id.root, open);
        v.setOnClickPendingIntent(R.id.refresh, refreshTap);   // only visible on the big and list designs
        if (r == null) {
            r = new Logic();
            r.nowTitle = r.focusTitle = "CLASS TIMETABLE";
            r.nowName = r.focus = "Open the app once with internet";
            r.nextTitle = "";
        }

        // ---- colours ----
        v.setInt(R.id.root, "setBackgroundResource", pal.bg);
        v.setInt(R.id.card_now, "setBackgroundResource", pal.cardNow);
        v.setInt(R.id.card_next, "setBackgroundResource", pal.cardNext);
        v.setInt(R.id.bar_now, "setBackgroundColor", pal.barNow);
        v.setInt(R.id.bar_next, "setBackgroundColor", pal.barNext);
        v.setInt(R.id.divider, "setBackgroundColor", pal.divider);
        for (int id : NAMES) v.setTextColor(id, pal.text);
        for (int id : SUBS) v.setTextColor(id, pal.sub);
        v.setTextColor(R.id.now_title, pal.labNow);
        v.setTextColor(R.id.focus_title, pal.labNow);
        v.setTextColor(R.id.next_title, pal.labNext);
        v.setTextColor(R.id.timer_label, pal.sub);
        v.setTextColor(R.id.timer, pal.timer);

        // ---- text. Small designs show a short teacher name (without "Prof." / "Dr.") ----
        boolean small = layout == R.layout.widget || layout == R.layout.widget_chip || layout == R.layout.widget_square;
        String nowProf = small ? shortProf(r.nowProf) : r.nowProf, nextProf = small ? shortProf(r.nextProf) : r.nextProf;
        v.setTextViewText(R.id.now_title, r.nowTitle);
        v.setTextViewText(R.id.now_name, r.nowName);
        v.setTextViewText(R.id.now_prof, layout == R.layout.widget_chip ? shortProf(r.focusProf) : nowProf);
        v.setTextViewText(R.id.next_title, r.nextTitle);
        v.setTextViewText(R.id.next_name, layout == R.layout.widget_square ? squareNext(r) : r.nextName);
        v.setTextViewText(R.id.next_prof, nextProf);
        v.setTextViewText(R.id.focus_title, r.focusTitle);
        v.setTextViewText(R.id.focus, r.focus);
        v.setTextViewText(R.id.timer_label, r.timerLabel);
        v.setTextViewText(R.id.refresh, "REFRESH");
        // hide teacher lines that are empty so the layout does not leave a gap
        v.setViewVisibility(R.id.now_prof, (layout == R.layout.widget_chip ? r.focusProf : r.nowProf).isEmpty() ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.next_prof, r.nextProf.isEmpty() ? View.GONE : View.VISIBLE);

        // ---- the live countdown ----
        boolean timed = r.until > 0;
        v.setViewVisibility(R.id.timer_box, timed ? View.VISIBLE : View.GONE);
        if (timed) setTimer(v, R.id.timer, R.id.timer_label, r.until, r.timerLabel);

        if (layout == R.layout.widget_list) fillList(v, r, pal);
        return v;
    }

    /** Sets a Chronometer to count down to "until". Android 6 and older cannot, so they get a clock time. */
    static void setTimer(RemoteViews v, int timerId, int labelId, long until, String label) {
        if (Build.VERSION.SDK_INT >= 24) {
            v.setChronometer(timerId, SystemClock.elapsedRealtime() + until - System.currentTimeMillis(), null, true);
            v.setChronometerCountDown(timerId, true);
        } else {
            String t = new java.text.SimpleDateFormat("h:mm a", Locale.US).format(new Date(until));
            v.setViewVisibility(timerId, View.GONE);
            v.setViewVisibility(labelId, View.VISIBLE);
            v.setTextViewText(labelId, (label.startsWith("STARTS") ? "STARTS " : "ENDS ") + t);
        }
    }

    /** Today's schedule: up to 6 rows. Finished classes fade, the running one is highlighted with a timer. */
    static void fillList(RemoteViews v, Logic r, WidgetTheme.Palette pal) {
        v.setTextViewText(R.id.head_title, "Today's schedule");
        v.setTextViewText(R.id.head_sub, r.headDay);
        v.setTextColor(R.id.head_title, pal.text);
        int shown = 0;
        if (r.rowCount > 0) {
            int first = 0;                                           // first row that is not finished
            while (first < r.rowCount && r.rowState[first] == 0) first++;
            int start = Math.max(0, first - 1);                      // keep one finished row above, for context
            if (start + ROW.length > r.rowCount) start = Math.max(0, r.rowCount - ROW.length);
            for (int k = 0; k < ROW.length && start + k < r.rowCount; k++, shown++) {
                int i = start + k, st = r.rowState[i];
                v.setViewVisibility(ROW[k], View.VISIBLE);
                v.setTextViewText(RT[k], r.rowTime[i]);
                v.setTextViewText(RN[k], r.rowName[i]);
                v.setTextViewText(RP[k], r.rowProf[i]);
                int main = st == 0 ? pal.sub : st == 1 ? pal.labNow : pal.text;
                v.setTextColor(RN[k], main);
                v.setTextColor(RT[k], st == 1 ? pal.labNow : pal.sub);
                v.setTextColor(RP[k], pal.sub);
                v.setInt(ROW[k], "setBackgroundResource", st == 1 ? pal.rowCur : st == 2 ? pal.rowNext : R.drawable.tint_none);
                if (st == 1 && Build.VERSION.SDK_INT >= 24) {
                    v.setViewVisibility(RC[k], View.VISIBLE);
                    v.setTextColor(RC[k], pal.timer);
                    v.setChronometer(RC[k], SystemClock.elapsedRealtime() + r.rowEnd[i] - System.currentTimeMillis(), null, true);
                    v.setChronometerCountDown(RC[k], true);
                } else {
                    v.setViewVisibility(RC[k], View.GONE);
                }
            }
        } else {
            // no classes today (holiday, Sunday, exam day...): say why, then show the next class
            String[][] lines = {
                {"", r.nowName, r.nowProf},
                {"", r.nextName.isEmpty() ? "" : "Next: " + r.nextName, r.nextName.isEmpty() ? "" : whenText(r) + (r.nextProf.isEmpty() ? "" : "  " + shortProf(r.nextProf))}};
            for (int k = 0; k < lines.length; k++) {
                if (lines[k][1].isEmpty()) continue;
                v.setViewVisibility(ROW[k], View.VISIBLE);
                v.setTextViewText(RT[k], lines[k][0]);
                v.setTextViewText(RN[k], lines[k][1]);
                v.setTextViewText(RP[k], lines[k][2]);
                v.setTextColor(RN[k], k == 0 ? pal.labNow : pal.text);
                v.setTextColor(RP[k], pal.sub);
                v.setInt(ROW[k], "setBackgroundResource", k == 0 ? pal.rowCur : pal.rowNext);
                v.setViewVisibility(RC[k], View.GONE);
                shown = k + 1;
            }
        }
        for (int k = shown; k < ROW.length; k++) v.setViewVisibility(ROW[k], View.GONE);
    }

    /** "NEXT · Tomorrow 10:00 AM" -> "Tomorrow 10:00 AM" */
    static String whenText(Logic r) {
        int i = r.nextTitle.indexOf("\u00b7");
        return i < 0 ? r.nextTitle : r.nextTitle.substring(i + 1).trim();
    }

    /** Square tile: "Next: EMMI  Nita Vishwakarma". */
    static String squareNext(Logic r) {
        if (r.nextName.isEmpty()) return "";
        String p = shortProf(r.nextProf);
        return "Next: " + r.nextName + (p.isEmpty() ? "" : "  " + p);
    }

    /** "Prof. Nita Vishwakarma" -> "Nita Vishwakarma" for the small designs. */
    static String shortProf(String prof) {
        return prof == null ? "" : prof.replace("Prof. ", "").replace("Dr. ", "");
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
