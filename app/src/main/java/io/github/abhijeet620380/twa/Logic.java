package io.github.abhijeet620380.twa;

import java.util.*;
import org.json.*;

/** Same rules as the web page. No Android classes, so it can be tested on a computer. */
final class Logic {
    static final class Row { String t, s, p, end; int c, st; long from, to; }   // st: 0 done, 1 now, 2 later
    String msg = "", later = "", day = "";
    List<Row> rows = new ArrayList<>();
    Row now, next;
    long redraw;

    static String key(Calendar c) {
        return String.format(Locale.US, "%04d-%02d-%02d", c.get(1), c.get(2) + 1, c.get(5));
    }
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
    /** "Next: Monday 10:00 AM · AE" = first class of the next working day */
    static String later(JSONObject d, Calendar now, JSONArray slots, String start) throws JSONException {
        Calendar c = (Calendar) now.clone();
        for (int k = 0; k < 21; k++) {   // long enough to skip vacations
            c.add(Calendar.DATE, 1);
            List<String[]> nx = day(d, c);
            if (nx == null || holiday(d, c) != null || key(c).compareTo(start) < 0 || d.getJSONObject("exams").has(key(c))) continue;
            for (int i = 0; i < nx.size() && i < slots.length(); i++)
                if (!nx.get(i)[0].isEmpty())
                    return "Next: " + c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.US) + " " + ap(slots.getJSONArray(i).getString(0)) + " · " + clean(nx.get(i)[0]);
        }
        return "";
    }

    static Logic at(String json, Calendar now) throws JSONException {
        JSONObject d = new JSONObject(json);
        Logic r = new Logic();
        long t = now.getTimeInMillis();
        Calendar mid = (Calendar) now.clone();
        mid.add(Calendar.DATE, 1);
        r.redraw = at(mid, "00:01");
        r.day = now.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.US);
        JSONArray slots = d.getJSONArray("slots");
        String hol = holiday(d, now), start = d.optString("semesterStart", "");
        JSONArray exam = d.getJSONObject("exams").optJSONArray(key(now));
        List<String[]> m = day(d, now);

        if (exam != null) {
            StringBuilder b = new StringBuilder("Exam today: ");
            for (int i = 0; i < exam.length(); i++) b.append(i > 0 ? ", " : "").append(clean(exam.getJSONArray(i).getString(0)));
            r.msg = b.toString();
            r.later = later(d, now, slots, start);
            return r;
        }
        if (hol == null && key(now).compareTo(start) >= 0 && m != null) {
            int n = Math.min(m.size(), slots.length());
            for (int i = 0; i < n; i++) {
                String[] c = m.get(i);
                if (c[0].isEmpty() || (i > 0 && m.get(i - 1) == c)) continue;
                int last = i;
                while (last + 1 < n && m.get(last + 1) == c) last++;
                Row w = new Row();
                w.s = clean(c[0]);
                w.p = label(d, c[0]);
                w.c = c[0].equals("LUNCH") ? 5 : color(w.s);
                w.t = ap(slots.getJSONArray(i).getString(0));
                w.end = ap(slots.getJSONArray(last).getString(1));
                w.from = at(now, slots.getJSONArray(i).getString(0));
                w.to = at(now, slots.getJSONArray(last).getString(1));
                w.st = t >= w.to ? 0 : t >= w.from ? 1 : 2;
                r.rows.add(w);
                if (w.st == 1) r.now = w;
                else if (w.st == 2 && r.next == null) r.next = w;
            }
        }
        if (r.now != null) r.redraw = Math.min(r.redraw, r.now.to);
        else if (r.next != null) r.redraw = Math.min(r.redraw, r.next.from);
        if (r.now == null && r.next == null) {
            r.msg = hol != null ? "Day off: " + hol : key(now).compareTo(start) < 0 ? "Classes start soon" : r.rows.isEmpty() ? "No classes today" : "All classes done";
            r.later = later(d, now, slots, start);
        }
        return r;
    }
}
