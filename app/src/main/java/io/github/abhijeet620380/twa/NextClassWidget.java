package io.github.abhijeet620380.twa;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.Scanner;

/** All home screen widgets. Each small class at the bottom is one widget in the Android widget list. */
public class NextClassWidget {
    static final String DATA = "https://abhijeet620380.github.io/timetable/timetable.json";
    static final String TICK = "io.github.abhijeet620380.twa.TICK";
    // what a widget shows
    static final int TIMER = 1, NEXTONLY = 2, NEXTL = 4, PROG = 8, FULL = 16, REM = 32, CHIPS = 64, TEACHNEXT = 128, HERO = 256;
    static final int[] PAL = {R.drawable.p0, R.drawable.p1, R.drawable.p2, R.drawable.p3, R.drawable.p4, R.drawable.p5};
    static final int WHITE = 0xFFFFFFFF, DARK = 0xFF0F172A, YELLOW = 0xFFFDE047;

    static String j(String... a) {
        StringBuilder b = new StringBuilder();
        for (String s : a) if (s != null && !s.isEmpty()) b.append(b.length() > 0 ? " · " : "").append(s);
        return b.toString();
    }

    public static abstract class Base extends AppWidgetProvider {
        abstract int layout();
        abstract int bg();
        int mode() { return TIMER | NEXTL | PROG; }
        int fg() { return WHITE; }
        int chipBg() { return 0; }
        int chipFg() { return YELLOW; }

        @Override public void onReceive(Context ctx, Intent in) {
            super.onReceive(ctx, in);
            final PendingResult res = goAsync();
            final Context c = ctx.getApplicationContext();
            new Thread(() -> { try { refresh(c); } finally { res.finish(); } }).start();
        }

        RemoteViews build(Context c, Logic r, boolean ok) {
            int L = layout(), m = mode(), fg = fg();
            RemoteViews v = new RemoteViews(c.getPackageName(), L);
            v.setInt(R.id.root, "setBackgroundResource", bg());
            Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            if (open != null) v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE));
            boolean only = (m & NEXTONLY) != 0, list = L == R.layout.w_list, card = L == R.layout.w_card, pill = L == R.layout.w_pill;
            Logic.Row main = r == null ? null : only ? r.next : r.now != null ? r.now : r.next;
            String nlLong = r != null && r.now != null && r.next != null ? "Next · " + j(r.next.s, r.next.p, r.next.t) : "";
            String nlShort = r != null && r.now != null && r.next != null ? "Next: " + r.next.s + " " + r.next.t : "";

            v.setTextViewText(R.id.subj, r == null ? "Class Timetable" : main != null ? main.s : r.msg);
            v.setTextViewText(R.id.teach, r == null ? (ok ? "" : "Open the app once with internet")
                    : (m & TEACHNEXT) != 0 && !nlShort.isEmpty() ? nlShort : main != null ? main.p : r.later);
            v.setTextColor(R.id.subj, fg);
            v.setTextColor(R.id.teach, fg);

            boolean tm = (m & TIMER) != 0 && !only && main != null;
            v.setViewVisibility(R.id.timer, tm ? View.VISIBLE : View.GONE);
            if (tm) {
                long target = r.now != null ? r.now.to : r.next.from;
                v.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + target - System.currentTimeMillis(), null, true);
                v.setChronometerCountDown(R.id.timer, true);
                v.setInt(R.id.timer, "setBackgroundResource", chipBg());
                v.setTextColor(R.id.timer, chipFg());
            }
            if (pill) {
                boolean show = only && main != null;
                v.setViewVisibility(R.id.chip, show ? View.VISIBLE : View.GONE);
                if (show) {
                    v.setTextViewText(R.id.chip, main.t);
                    v.setInt(R.id.chip, "setBackgroundResource", chipBg());
                    v.setTextColor(R.id.chip, chipFg());
                }
            }
            if (list || card || L == R.layout.w_ring) {
                int pct = r != null && r.now != null && r.now.to > r.now.from ? (int) ((System.currentTimeMillis() - r.now.from) * 100 / (r.now.to - r.now.from)) : 0;
                v.setProgressBar(R.id.prog, 100, pct, false);
                if (L != R.layout.w_ring) v.setViewVisibility(R.id.prog, (m & PROG) != 0 ? View.VISIBLE : View.GONE);
            }
            if (list || card || L == R.layout.w_small || L == R.layout.w_ring) {
                String nl = list || card ? nlLong : nlShort;
                v.setTextViewText(R.id.nextl, nl);
                v.setTextColor(R.id.nextl, fg);
                v.setViewVisibility(R.id.nextl, (m & NEXTL) != 0 && !nl.isEmpty() ? View.VISIBLE : View.GONE);
            }
            if (card) {
                v.setTextViewText(R.id.lbl, r == null ? "" : r.now != null && !only ? "NOW · ends " + r.now.end : r.next != null ? "NEXT · starts " + r.next.t : "TODAY");
                v.setTextColor(R.id.lbl, fg);
            }
            if (list || card) {
                boolean chips = (m & CHIPS) != 0;
                int cnt = 0, rem = 0;
                v.removeAllViews(R.id.list);
                if (r != null) for (Logic.Row w : r.rows) {
                    if (w.st == 2 && w.c != 5) rem++;
                    if ((m & FULL) != 0 || ((m & (REM | CHIPS)) != 0 && w.st == 2 && w.c != 5 && (!chips || cnt < 3))) {
                        v.addView(R.id.list, row(c, w, chips, fg));
                        cnt++;
                    }
                }
                v.setViewVisibility(R.id.list, (m & (FULL | REM | CHIPS)) != 0 ? View.VISIBLE : View.GONE);
                if (list) {
                    v.setViewVisibility(R.id.hero, (m & HERO) != 0 ? View.VISIBLE : View.GONE);
                    v.setViewVisibility(R.id.title, (m & HERO) != 0 ? View.GONE : View.VISIBLE);
                    v.setTextViewText(R.id.title, r == null ? "" : "REMAINING TODAY · " + rem + (rem == 1 ? " class" : " classes"));
                    v.setTextColor(R.id.title, fg);
                }
            }
            return v;
        }
    }

    static RemoteViews row(Context c, Logic.Row w, boolean chip, int fg) {
        RemoteViews v = new RemoteViews(c.getPackageName(), chip ? R.layout.row_chip : R.layout.row_full);
        int col = w.st == 0 ? (fg & 0x00FFFFFF) | 0x99000000 : fg;
        v.setTextViewText(R.id.rt, w.t);
        v.setTextViewText(R.id.rs, w.s);
        v.setTextColor(R.id.rt, col);
        v.setTextColor(R.id.rs, col);
        if (chip) v.setInt(R.id.rr, "setBackgroundResource", PAL[w.c]);
        else {
            v.setTextViewText(R.id.rp, w.p);
            v.setTextColor(R.id.rp, col);
            v.setInt(R.id.rc, "setBackgroundResource", PAL[w.c]);
            v.setInt(R.id.rr, "setBackgroundResource", w.st == 1 ? R.drawable.hl : 0);
        }
        return v;
    }

    // ---- the widgets (A, C, D, E in the design samples) ----
    public static class Full extends Base {      // A: full day, dark
        int layout() { return R.layout.w_list; } int bg() { return R.drawable.bg_dark; }
        int mode() { return FULL | HERO | TIMER | PROG | NEXTL; }
    }
    public static class Medium extends Base {    // C: now + next, blue
        int layout() { return R.layout.w_card; } int bg() { return R.drawable.bg_blue; }
    }
    public static class Small extends Base {     // C: small, orange
        int layout() { return R.layout.w_small; } int bg() { return R.drawable.bg_orange; }
        int mode() { return TIMER | NEXTL; } int chipFg() { return WHITE; }
    }
    public static class Bar1 extends Base {      // D1: slim light bar
        int layout() { return R.layout.w_pill; } int bg() { return R.drawable.bg_light; }
        int mode() { return TIMER; } int fg() { return DARK; }
        int chipBg() { return R.drawable.chip_orange; } int chipFg() { return WHITE; }
    }
    public static class Bar2 extends Base {      // D2: slim dark bar with next class
        int layout() { return R.layout.w_pill; } int bg() { return R.drawable.bg_slate; }
        int mode() { return TIMER | TEACHNEXT; }
        int chipBg() { return R.drawable.chip_yellow; } int chipFg() { return DARK; }
    }
    public static class Bar3 extends Base {      // D3: next class only (3x1)
        int layout() { return R.layout.w_pill; } int bg() { return R.drawable.bg_blue; }
        int mode() { return NEXTONLY; }
        int chipBg() { return R.drawable.chip_white; } int chipFg() { return 0xFF1E3A8A; }
    }
    public static class Bar4 extends Base {      // D4: tiny next class (2x1)
        int layout() { return R.layout.w_pill; } int bg() { return R.drawable.bg_green; }
        int mode() { return NEXTONLY; }
        int chipBg() { return R.drawable.chip_white; } int chipFg() { return 0xFF047857; }
    }
    public static class Chips extends Base {     // E5: now + next three
        int layout() { return R.layout.w_card; } int bg() { return R.drawable.bg_dark; }
        int mode() { return TIMER | CHIPS; }
    }
    public static class Ring extends Base {      // E6: ring countdown
        int layout() { return R.layout.w_ring; } int bg() { return R.drawable.bg_slate; }
        int mode() { return TIMER | PROG | NEXTL; } int chipFg() { return WHITE; }
    }
    public static class Remain extends Base {    // E7: remaining today, light
        int layout() { return R.layout.w_list; } int bg() { return R.drawable.bg_light; }
        int mode() { return REM; } int fg() { return DARK; }
    }
    public static class Grad extends Base {      // E8: gradient
        int layout() { return R.layout.w_card; } int bg() { return R.drawable.bg_grad; }
        int mode() { return TIMER | NEXTL; }
        int chipBg() { return R.drawable.chip_glass; } int chipFg() { return WHITE; }
    }

    static final Base[] ALL = {new Full(), new Medium(), new Small(), new Bar1(), new Bar2(), new Bar3(), new Bar4(), new Chips(), new Ring(), new Remain(), new Grad()};

    static void refresh(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent tick = PendingIntent.getBroadcast(c, 0, new Intent(c, Full.class).setAction(TICK), PendingIntent.FLAG_IMMUTABLE);
        boolean any = false;
        for (Base b : ALL) if (mgr.getAppWidgetIds(new ComponentName(c, b.getClass())).length > 0) any = true;
        if (!any) { am.cancel(tick); return; }

        SharedPreferences p = c.getSharedPreferences("widget", Context.MODE_PRIVATE);
        String json = p.getString("json", null);
        if (json == null || System.currentTimeMillis() - p.getLong("time", 0) > 25 * 60000L) {
            String fresh = download();
            if (fresh != null) {
                json = fresh;
                p.edit().putString("json", json).putLong("time", System.currentTimeMillis()).apply();
            }
        }
        Logic r = null;
        try { if (json != null) r = Logic.at(json, Calendar.getInstance()); } catch (Exception ignored) { }
        for (Base b : ALL) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(c, b.getClass()));
            if (ids.length > 0) mgr.updateAppWidget(ids, b.build(c, r, json != null));
        }
        long when = r != null ? r.redraw + 1000 : System.currentTimeMillis() + 30 * 60000L;
        am.setAndAllowWhileIdle(AlarmManager.RTC, when, tick);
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
