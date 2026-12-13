package io.github.abhijeet620380.twa;

import java.util.*;
import org.json.*;

/** Works out what the widgets show. Same rules as the web page. No Android classes, so it can be tested on a computer. */
final class Logic {
    static final class Row { String t, rg, s, p, end, sh, eh; int c, st; long from, to; boolean lunch, multi; }   // st: 0 done, 1 now, 2 later
    String msg = "", tag = "", tomHead = "", tomShort = "";
    List<Row> today = new ArrayList<>(), tom = new ArrayList<>();
    Row now, next, focus, after, tomFirst;
    int mode, level;      // mode: 0 class running, 1 waiting for a class today, 2 showing the next working day. level: countdown colour 0 green, 1 orange, 2 red
    long target, redraw;

    static String key(Calendar c) { return String.format(Locale.US, "%04d-%02d-%02d", c.get(1), c.get(2) + 1, c.get(5)); }
    static long at(Calendar day, String hm) {
        Calendar c = (Calendar) day.clone();
        String[] p = hm.split(":");
        c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0]));
        c.set(Calendar.MINUTE, Integer.parseInt(p[1]));
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
    /** "13:20" -> "1:20 PM" */
    static String ap(String hm) {
        String[] p = hm.split(":");
        int h = Integer.parseInt(p[0]);
        return (h % 12 == 0 ? 12 : h % 12) + ":" + p[1] + (h < 12 ? " AM" : " PM");
    }
    /** "14:00","15:20" -> "2:00–3:20 PM" */
    static String range(String a, String b) {
        String x = ap(a), y = ap(b);
        return x.endsWith(y.substring(y.length() - 2)) ? x.substring(0, x.length() - 3) + "–" + y : x + "–" + y;
    }
    /** removes the subject code at the end: "AE (EX305)" -> "AE" */
    static String clean(String s) { return s.replaceAll("\\s*\\([A-Z]{1,5}\\d{0,4}\\)$", "").trim(); }
    static int color(String s) { return Math.abs(s.replaceAll("(?i)\\s*lab$", "").toUpperCase(Locale.US).hashCode()) % 5; }

    static String holiday(JSONObject d, Calendar c) throws JSONException {
        String k = key(c), n = d.getJSONObject("holidays").optString(k, "");
        if (!n.isEmpty()) return n;
        if (c.get(7) == Calendar.SATURDAY) {
            int w = (c.get(5) + 6) / 7;
            String from = d.optString("thirdSaturdayHolidayFrom", "");
            if (w == 4 && d.optBoolean("fourthSaturdayHoliday")) return "4th Saturday Holiday";
            if (w == 3 && !from.isEmpty() && k.substring(0, 7).compareTo(from) >= 0) return "3rd Saturday Holiday";
        }
        return c.get(7) == Calendar.SUNDAY ? "Sunday" : null;
    }
    /** One entry per slot. A lab over two slots is the same array object twice. */
    static List<String[]> day(JSONObject d, Calendar c) throws JSONException {
        JSONObject s = d.getJSONObject("schedule").optJSONObject(c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.US));
        if (s == null) return null;
        List<String[]> out = new ArrayList<>();
        add(out, s.getJSONArray("before"));
        if (d.optBoolean("lunch", true)) out.add(new String[]{"LUNCH"});
        JSONArray after = s.optJSONArray("after");
        if (after != null) add(out, after);
        return out;
    }
    static void add(List<String[]> out, JSONArray a) throws JSONException {
        for (int i = 0; i < a.length(); i++) {
            String[] p = a.getString(i).split("\\|");
            String[] cell = {p.length > 0 ? p[0] : ""};
            for (int j = 0, n = p.length > 1 ? Integer.parseInt(p[1]) : 1; j < n; j++) out.add(cell);
        }
    }
    static String label(JSONObject d, String cell) throws JSONException {
        Set<String> names = new LinkedHashSet<>();
        JSONArray f = d.optJSONArray("faculty");
        for (int i = 0; f != null && i < f.length(); i++) {
            JSONArray m = f.getJSONObject(i).getJSONArray("match");
            for (int j = 0; j < m.length(); j++) {
                String x = m.getString(j);
                if (x.equals("TG") ? cell.equals("TG") : cell.contains(x)) names.add(f.getJSONObject(i).getString("name"));
            }
        }
        return String.join(" / ", names);
    }

    /** All classes of one day. Two lectures of the same subject in a row become one. */
    static List<Row> rowsFor(JSONObject d, Calendar c, long t) throws JSONException {
        List<Row> out = new ArrayList<>();
        List<String[]> m = day(d, c);
        if (m == null) return out;
        JSONArray sl = d.getJSONArray("slots");
        int n = Math.min(m.size(), sl.length());
        for (int i = 0; i < n; i++) {
            String[] cell = m.get(i);
            if (cell[0].isEmpty() || (i > 0 && m.get(i - 1) == cell)) continue;
            int last = i;
            while (last + 1 < n && m.get(last + 1) == cell) last++;
            Row w = new Row();
            w.s = clean(cell[0]);
            w.p = label(d, cell[0]);
            w.lunch = cell[0].equals("LUNCH");
            w.c = w.lunch ? 5 : color(w.s);
            w.sh = sl.getJSONArray(i).getString(0);
            w.eh = sl.getJSONArray(last).getString(1);
            w.multi = last > i;
            Row prev = out.isEmpty() ? null : out.get(out.size() - 1);
            if (prev != null && !w.lunch && !prev.lunch && prev.s.equals(w.s) && prev.p.equals(w.p) && prev.eh.equals(w.sh)) {
                prev.eh = w.eh;
                prev.multi = true;
                continue;
            }
            out.add(w);
        }
        for (Row w : out) {
            w.t = ap(w.sh);
            w.end = ap(w.eh);
            w.rg = w.multi ? range(w.sh, w.eh) : w.t;
            w.from = at(c, w.sh);
            w.to = at(c, w.eh);
            w.st = t >= w.to ? 0 : t >= w.from ? 1 : 2;
        }
        return out;
    }
    static Row following(List<Row> l, Row w) {
        int i = l.indexOf(w);
        return i >= 0 && i + 1 < l.size() ? l.get(i + 1) : null;
    }
    /** the next working day (skips holidays, Sundays and exam days) */
    static void tomorrow(JSONObject d, Calendar now, long t, String start, Logic r) throws JSONException {
        Calendar c = (Calendar) now.clone();
        for (int k = 1; k <= 21; k++) {   // long enough to skip vacations
            c.add(Calendar.DATE, 1);
            if (day(d, c) == null || holiday(d, c) != null || key(c).compareTo(start) < 0 || d.getJSONObject("exams").has(key(c))) continue;
            List<Row> l = rowsFor(d, c, t);
            Row first = null;
            for (Row w : l) if (!w.lunch) { first = w; break; }
            if (first == null) continue;
            String nm = c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.US);
            r.tom = l;
            r.tomFirst = first;
            r.tomShort = k == 1 ? "TOMORROW" : nm.toUpperCase(Locale.US);
            r.tomHead = k == 1 ? "TOMORROW · " + nm : nm.toUpperCase(Locale.US);
            return;
        }
    }

    static Logic at(String json, Calendar now) throws JSONException {
        JSONObject d = new JSONObject(json);
        Logic r = new Logic();
        long t = now.getTimeInMillis();
        Calendar mid = (Calendar) now.clone();
        mid.add(Calendar.DATE, 1);
        r.redraw = at(mid, "00:01");
        String start = d.optString("semesterStart", ""), hol = holiday(d, now);
        JSONArray exam = d.getJSONObject("exams").optJSONArray(key(now));
        if (exam != null) {
            StringBuilder b = new StringBuilder("Exam today: ");
            for (int i = 0; i < exam.length(); i++) b.append(i > 0 ? ", " : "").append(clean(exam.getJSONArray(i).getString(0)));
            r.msg = b.toString();
        } else if (hol != null) r.msg = "Day off: " + hol;
        else if (key(now).compareTo(start) < 0) r.msg = "Classes start soon";
        else {
            r.today = rowsFor(d, now, t);
            r.msg = r.today.isEmpty() ? "No classes today" : "All classes done";
        }
        for (Row w : r.today) {
            if (w.st == 1) r.now = w;
            else if (w.st == 2 && r.next == null) r.next = w;
        }
        if (r.next == null) tomorrow(d, now, t, start, r);
        if (r.now != null) {
            r.mode = 0; r.focus = r.now; r.after = r.next; r.tag = "NOW · ends " + r.now.end; r.target = r.now.to;
        } else if (r.next != null) {
            r.mode = 1; r.focus = r.next; r.after = following(r.today, r.next); r.tag = "NEXT · starts " + r.next.t; r.target = r.next.from;
        } else {
            r.mode = 2; r.focus = r.tomFirst; r.tag = r.tomHead;
            if (r.tomFirst != null) { r.after = following(r.tom, r.tomFirst); r.target = r.tomFirst.from; }
        }
        long rem = r.target - t;
        r.level = rem > 600000 ? 0 : rem > 300000 ? 1 : 2;
        if (r.mode < 2) for (long s : new long[]{r.target, r.target - 600000, r.target - 300000}) if (s > t) r.redraw = Math.min(r.redraw, s);
        return r;
    }
}
