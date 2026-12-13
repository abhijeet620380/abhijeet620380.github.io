package io.github.abhijeet620380.twa;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Scanner;

/** The two home screen widgets: Full day and Next three. Each one changes what it shows with the size you give it. */
public class NextClassWidget {
    static final String DATA = "https://abhijeet620380.github.io/timetable/timetable.json";
    static final String TICK = "io.github.abhijeet620380.twa.TICK";
    static final int[] PAL = {R.drawable.p0, R.drawable.p1, R.drawable.p2, R.drawable.p3, R.drawable.p4, R.drawable.p5};
    static final int[] COL = {0xFF4ADE80, 0xFFFB923C, 0xFFF87171};   // countdown: green, orange (10 min), red (5 min)
    static final int WHITE = 0xFFFFFFFF, MUTED = 0xFFCBD5E1, YEL = 0xFFFDE047, AMBER = 0xFFFBBF24;

    static String j(String... a) {
        StringBuilder b = new StringBuilder();
        for (String s : a) if (s != null && !s.isEmpty()) b.append(b.length() > 0 ? " · " : "").append(s);
        return b.toString();
    }
    static void txt(RemoteViews v, int id, String s, int col) { v.setTextViewText(id, s == null ? "" : s); v.setTextColor(id, col); }
    static void show(RemoteViews v, int id, boolean on) { v.setViewVisibility(id, on ? View.VISIBLE : View.GONE); }

    static RemoteViews base(Context c, int layout) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        v.setInt(R.id.root, "setBackgroundResource", R.drawable.bg_dark);
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (open != null) v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
    static void timer(RemoteViews v, int id, Logic r) {
        show(v, id, true);
        v.setChronometer(id, SystemClock.elapsedRealtime() + r.target - System.currentTimeMillis(), null, true);
        v.setChronometerCountDown(id, true);
        v.setTextColor(id, COL[r.level]);
    }
    /** progress bar of the running class, in the colour of the countdown */
    static void prog(RemoteViews v, Logic r) {
        int[] ids = {R.id.p0, R.id.p1, R.id.p2};
        for (int i = 0; i < 3; i++) show(v, ids[i], r.mode == 0 && i == r.level);
        if (r.mode == 0) {
            long len = r.now.to - r.now.from;
            v.setProgressBar(ids[r.level], 100, len > 0 ? (int) ((System.currentTimeMillis() - r.now.from) * 100 / len) : 0, false);
        }
    }
    static String nextLine(Logic r) { return r.after == null ? "" : "Next · " + j(r.after.s, r.after.p, r.after.t); }

    // ---- the layouts (1x1, 2x2, one line, list, boxes) ----
    static RemoteViews blank(Context c, String text) {
        RemoteViews v = base(c, R.layout.w_bar);
        txt(v, R.id.subj, "Class Timetable", WHITE);
        txt(v, R.id.teach, text, MUTED);
        show(v, R.id.lbl, false); show(v, R.id.timer, false); show(v, R.id.nextl, false);
        return v;
    }
    static RemoteViews one(Context c, Logic r) {          // Full day 1x1: current class big, next class small
        RemoteViews v = base(c, R.layout.w_one);
        Logic.Row f = r.focus;
        if (f == null) {
            txt(v, R.id.subj, r.msg, WHITE);
            show(v, R.id.lbl, false); show(v, R.id.timer, false); show(v, R.id.nextl, false); show(v, R.id.nextt, false);
            return v;
        }
        String tg = r.mode == 0 ? "" : r.mode == 1 ? "NEXT" : r.tomShort;
        show(v, R.id.lbl, !tg.isEmpty());
        txt(v, R.id.lbl, tg, YEL);
        txt(v, R.id.subj, f.s, WHITE);
        timer(v, R.id.timer, r);
        boolean a = r.after != null;
        show(v, R.id.nextl, a); show(v, R.id.nextt, a);
        if (a) { txt(v, R.id.nextl, "Next: " + r.after.s, MUTED); txt(v, R.id.nextt, r.after.t, MUTED); }
        return v;
    }
    static RemoteViews oneN(Context c, Logic r) {         // Next three 1x1: next class big, current class small
        RemoteViews v = base(c, R.layout.w_one_n);
        Logic.Row big = r.mode == 0 ? (r.next != null ? r.next : r.tomFirst) : r.focus;
        if (big == null) big = r.now;
        if (big == null) {
            txt(v, R.id.subj, r.msg, WHITE);
            show(v, R.id.lbl, false); show(v, R.id.time, false); show(v, R.id.nowl, false); show(v, R.id.timer, false);
            return v;
        }
        boolean tmr = big == r.tomFirst;
        txt(v, R.id.lbl, tmr ? r.tomShort : "NEXT", YEL);
        txt(v, R.id.subj, big.s, WHITE);
        txt(v, R.id.time, big.t, WHITE);
        if (r.mode == 2) { txt(v, R.id.nowl, "First class", MUTED); show(v, R.id.timer, false); }
        else { txt(v, R.id.nowl, r.mode == 0 ? r.now.s + " ·" : "Starts in", MUTED); timer(v, R.id.timer, r); }
        return v;
    }
    static RemoteViews two(Context c, Logic r) {          // 2x2 card
        RemoteViews v = base(c, R.layout.w_two);
        Logic.Row f = r.focus;
        if (f == null) {
            txt(v, R.id.subj, r.msg, WHITE);
            show(v, R.id.lbl, false); show(v, R.id.teach, false); show(v, R.id.timer, false); show(v, R.id.nextl, false);
            return v;
        }
        txt(v, R.id.lbl, r.tag, YEL);
        txt(v, R.id.subj, f.s, WHITE);
        txt(v, R.id.teach, r.mode == 2 ? j(f.p, f.rg) : f.p, WHITE);
        timer(v, R.id.timer, r);
        boolean a = r.after != null;
        show(v, R.id.nextl, a);
        if (a) txt(v, R.id.nextl, "Next: " + r.after.s + " " + r.after.t, MUTED);
        return v;
    }
    static RemoteViews bar(Context c, Logic r) {          // one line (2x1, 4x1)
        RemoteViews v = base(c, R.layout.w_bar);
        Logic.Row f = r.focus;
        if (f == null) {
            txt(v, R.id.subj, r.msg, WHITE);
            show(v, R.id.lbl, false); show(v, R.id.teach, false); show(v, R.id.timer, false); show(v, R.id.nextl, false);
            return v;
        }
        show(v, R.id.lbl, r.mode != 0);
        txt(v, R.id.lbl, r.tag, YEL);
        txt(v, R.id.subj, f.s, WHITE);
        txt(v, R.id.teach, r.mode == 2 ? j(f.p, f.rg) : f.p, WHITE);
        show(v, R.id.timer, false);
        if (r.mode != 2) timer(v, R.id.timer, r);
        boolean n = r.mode == 0 && r.after != null;
        show(v, R.id.nextl, n);
        if (n) txt(v, R.id.nextl, nextLine(r), MUTED);
        return v;
    }
    static RemoteViews row(Context c, Logic.Row w, int kind) {     // kind: 1 running (green glass), 2 upcoming (amber glass)
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.row_full);
        int col = w.st == 0 ? 0x99FFFFFF : WHITE;
        txt(v, R.id.rt, w.rg, col); txt(v, R.id.rs, w.s, col); txt(v, R.id.rp, w.p, col);
        v.setInt(R.id.rc, "setBackgroundResource", PAL[w.c]);
        v.setInt(R.id.rr, "setBackgroundResource", kind == 1 ? R.drawable.hl_now : kind == 2 ? R.drawable.hl_next : 0);
        txt(v, R.id.rtag, kind == 1 ? "NOW" : kind == 2 ? "NEXT" : "", kind == 1 ? COL[0] : AMBER);
        return v;
    }
    static RemoteViews list(Context c, Logic r, int hdp) {     // top card + list of classes, as many rows as fit
        RemoteViews v = base(c, R.layout.w_list);
        boolean hero = r.mode < 2 && r.focus != null;
        show(v, R.id.hero, hero);
        show(v, R.id.title, !hero);
        List<Logic.Row> src = hero ? r.today : r.tom;
        if (hero) {
            txt(v, R.id.subj, r.focus.s, WHITE);
            txt(v, R.id.teach, r.focus.p, WHITE);
            timer(v, R.id.timer, r);
            prog(v, r);
            show(v, R.id.nextl, r.after != null);
            txt(v, R.id.nextl, nextLine(r), MUTED);
        } else {
            int cnt = 0;
            for (Logic.Row w : src) if (!w.lunch) cnt++;
            txt(v, R.id.title, r.focus == null ? r.msg : r.tomHead + " · " + cnt + " classes", WHITE);
        }
        int fit = Math.max(0, (hdp - 20 - (hero ? 104 : 28)) / 26);
        List<Logic.Row> l = new ArrayList<>(src);
        while (l.size() > fit && !l.isEmpty() && l.get(0).st == 0) l.remove(0);      // finished classes go first
        while (l.size() > fit && !l.isEmpty()) l.remove(l.size() - 1);
        v.removeAllViews(R.id.list);
        for (Logic.Row w : l) v.addView(R.id.list, row(c, w, !hero ? 0 : w.st == 1 ? 1 : w == r.next ? 2 : 0));
        return v;
    }
    static RemoteViews chips(Context c, Logic r, int cols) {   // top line + coloured boxes that fill the height
        RemoteViews v = base(c, R.layout.w_chips);
        Logic.Row f = r.focus;
        for (int id : new int[]{R.id.p0, R.id.p1, R.id.p2}) show(v, id, false);
        if (f == null) {
            txt(v, R.id.subj, r.msg, WHITE);
            show(v, R.id.teach, false); show(v, R.id.timer, false);
            return v;
        }
        List<Logic.Row> pool = new ArrayList<>();
        if (r.mode == 2) {
            txt(v, R.id.subj, r.tomHead, WHITE);
            txt(v, R.id.teach, "First class in", MUTED);
            for (Logic.Row w : r.tom) if (!w.lunch) pool.add(w);
        } else {
            txt(v, R.id.subj, f.s, WHITE);
            txt(v, R.id.teach, f.p, MUTED);
            prog(v, r);
            for (Logic.Row w : r.today) if (!w.lunch && w.from >= f.to) pool.add(w);
        }
        timer(v, R.id.timer, r);
        v.removeAllViews(R.id.list);
        for (int i = 0; i < pool.size() && i < (cols >= 4 ? 3 : 2); i++) {
            Logic.Row w = pool.get(i);
            RemoteViews ch = new RemoteViews(c.getPackageName(), R.layout.row_chip);
            txt(ch, R.id.rs, w.s, WHITE); txt(ch, R.id.rp, w.p, WHITE); txt(ch, R.id.rt, w.t, WHITE);
            ch.setInt(R.id.rr, "setBackgroundResource", PAL[w.c]);
            v.addView(R.id.list, ch);
        }
        return v;
    }

    // ---- the two widgets ----
    public static abstract class Base extends AppWidgetProvider {
        abstract RemoteViews view(Context c, Logic r, int cols, int rows, int hdp);

        @Override public void onReceive(Context ctx, Intent in) {
            super.onReceive(ctx, in);
            final PendingResult res = goAsync();
            final Context c = ctx.getApplicationContext();
            new Thread(() -> { try { refresh(c); } finally { res.finish(); } }).start();
        }
    }
    public static class FullW extends Base {
        RemoteViews view(Context c, Logic r, int cols, int rows, int hdp) {
            if (cols <= 1) return one(c, r);
            if (rows <= 1) return bar(c, r);
            if (cols == 2) return two(c, r);
            return list(c, r, hdp);
        }
    }
    public static class ThreeW extends Base {
        RemoteViews view(Context c, Logic r, int cols, int rows, int hdp) {
            if (cols <= 1) return oneN(c, r);
            if (rows <= 1) return bar(c, r);
            if (cols == 2) return two(c, r);
            return chips(c, r, cols);
        }
    }

    static void refresh(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent tick = PendingIntent.getBroadcast(c, 0, new Intent(c, FullW.class).setAction(TICK), PendingIntent.FLAG_IMMUTABLE);
        Base[] all = {new FullW(), new ThreeW()};
        boolean any = false;
        for (Base b : all) if (mgr.getAppWidgetIds(new ComponentName(c, b.getClass())).length > 0) any = true;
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
        for (Base b : all) {
            for (int id : mgr.getAppWidgetIds(new ComponentName(c, b.getClass()))) {
                Bundle o = mgr.getAppWidgetOptions(id);
                int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110);
                int cols = Math.max(1, Math.round((w + 30) / 70f)), rows = Math.max(1, Math.round((h + 30) / 70f));
                mgr.updateAppWidget(id, r == null ? blank(c, json == null ? "Open the app once with internet" : "Could not read the timetable") : b.view(c, r, cols, rows, h));
            }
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
