package io.github.abhijeet620380.twa;

import java.util.*;
import org.json.*;

/** Same rules as the web page. No Android classes, so it can be tested on a computer. */
final class Logic {
    String head = "", main = "", sub = "";
    long until = 0;   // end/start time for the countdown (0 = none)
    long redraw;      // when the widget must be drawn again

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
        String name = c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.US);
        JSONObject s = d.getJSONObject("schedule").optJSONObject(name);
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
            int span = p.length > 1 ? Integer.parseInt(p[1]) : 1;
            for (int j = 0; j < span; j++) out.add(cell);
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

    static Logic at(String json, Calendar now) throws JSONException {
        JSONObject d = new JSONObject(json);
        Logic r = new Logic();
        long t = now.getTimeInMillis();
        Calendar midnight = (Calendar) now.clone();
        midnight.add(Calendar.DATE, 1);
        r.redraw = at(midnight, "00:01");
        JSONArray slots = d.getJSONArray("slots");
        String hol = holiday(d, now), start = d.optString("semesterStart", "");
        JSONArray exam = d.getJSONObject("exams").optJSONArray(key(now));
        List<String[]> m = day(d, now);

        if (exam != null) {
            r.head = "Exam today";
            for (int i = 0; i < exam.length(); i++) r.main += (i > 0 ? ", " : "") + exam.getJSONArray(i).getString(0);
            return r;
        }
        if (hol == null && key(now).compareTo(start) >= 0 && m != null) {
            int n = Math.min(m.size(), slots.length());
            for (int i = 0; i < n; i++) {
                long from = at(now, slots.getJSONArray(i).getString(0)), to = at(now, slots.getJSONArray(i).getString(1));
                String[] c = m.get(i);
                if (c[0].isEmpty() || t >= to) continue;
                int last = i;
                while (last + 1 < n && m.get(last + 1) == c) last++;
                to = at(now, slots.getJSONArray(last).getString(1));
                boolean on = t >= from;
                r.head = on ? "Ongoing · ends " + slots.getJSONArray(last).getString(1) : "Next · starts " + slots.getJSONArray(i).getString(0);
                r.main = c[0];
                r.sub = label(d, c[0]);
                r.until = r.redraw = on ? to : from;
                for (int j = last + 1; on && j < n; j++) {
                    if (m.get(j)[0].isEmpty()) continue;
                    r.sub += (r.sub.isEmpty() ? "" : "\n") + "Next: " + m.get(j)[0] + " at " + slots.getJSONArray(j).getString(0);
                    break;
                }
                return r;
            }
        }
        r.head = hol != null ? "Day off: " + hol : "No more classes today";
        Calendar c = (Calendar) now.clone();
        for (int k = 0; k < 21; k++) {   // long enough to skip vacations
            c.add(Calendar.DATE, 1);
            List<String[]> next = day(d, c);
            if (next == null || holiday(d, c) != null || key(c).compareTo(start) < 0 || d.getJSONObject("exams").has(key(c))) continue;
            for (int i = 0; i < next.size(); i++) {
                if (next.get(i)[0].isEmpty()) continue;
                r.main = next.get(i)[0];
                r.sub = c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.US) + " at " + slots.getJSONArray(i).getString(0);
                return r;
            }
        }
        return r;
    }
}
