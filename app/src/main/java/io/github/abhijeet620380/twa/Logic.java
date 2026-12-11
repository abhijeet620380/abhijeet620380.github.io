package io.github.abhijeet620380.twa;

import java.util.*;
import org.json.*;

/** Same rules as the web page. No Android classes, so it can be tested on a computer. */
final class Logic {
    String nowTitle = "NOW", nowName = "", nowProf = "";
    String nextTitle = "NEXT", nextName = "", nextProf = "";
    String focusTitle = "", focus = "";   // the single class shown on the tiny 1x1 widget
    String timerLabel = "";               // "ENDS IN" or "STARTS IN"
    long until = 0;   // end/start time for the countdown (0 = none)
    long redraw;      // when the widget must be drawn again
    String focusProf = "";                // teacher of the single class shown on the 1x1 / 2x1 widgets
    String headDay = "";                  // "Thu, 10 Dec" for the heading of the schedule-list widget

    // ---- Today's schedule rows (for the 4x3 list widget) ----
    static final int ROWS_MAX = 12;
    int rowCount = 0;
    String[] rowTime = new String[ROWS_MAX], rowName = new String[ROWS_MAX], rowProf = new String[ROWS_MAX];
    long[] rowEnd = new long[ROWS_MAX];   // end time of the row (used for the live timer on the running row)
    int[] rowState = new int[ROWS_MAX];   // 0 finished, 1 running, 2 next, 3 later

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
    /** "14:00" -> "2:00 PM" */
    static String ampm(String hm) {
        String[] p = hm.split(":");
        int h = Integer.parseInt(p[0].trim()), m = Integer.parseInt(p[1].trim());
        return String.format(Locale.US, "%d:%02d %s", h % 12 == 0 ? 12 : h % 12, m, h < 12 ? "AM" : "PM");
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
        StringBuilder sb = new StringBuilder();      // joined by hand: String.join needs Android 8
        for (String n : names) { if (sb.length() > 0) sb.append(" / "); sb.append(n); }
        return sb.toString();
    }
    /** "AE (EX305)" -> "AE". Only subject codes like EX305 are removed; "CRT (SJ)" stays. */
    static String clean(String cell) {
        return cell.replaceAll("\\s*\\([A-Z]{2,3}\\d{3}\\)", "").trim();
    }
    static void setNext(JSONObject d, Logic r, String cell, String when) throws JSONException {
        r.nextTitle = "NEXT · " + when;
        r.nextName = clean(cell);
        r.nextProf = label(d, cell);
    }
    /** First class on a later day (skips holidays, exams and vacations). */
    static void later(JSONObject d, Calendar now, String start, JSONArray slots, Logic r) throws JSONException {
        Calendar c = (Calendar) now.clone();
        for (int k = 0; k < 21; k++) {
            c.add(Calendar.DATE, 1);
            List<String[]> next = day(d, c);
            if (next == null || holiday(d, c) != null || key(c).compareTo(start) < 0 || d.getJSONObject("exams").has(key(c))) continue;
            for (int i = 0; i < next.size() && i < slots.length(); i++) {
                if (next.get(i)[0].isEmpty()) continue;
                String when = k == 0 ? "Tomorrow" : c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.US);
                setNext(d, r, next.get(i)[0], when + " " + ampm(slots.getJSONArray(i).getString(0)));
                return;
            }
        }
    }

    /** Fills the schedule rows for today. A lab that spans two slots becomes one row. */
    static void buildRows(Calendar now, List<String[]> m, JSONArray slots, JSONObject d, Logic r) throws JSONException {
        long t = now.getTimeInMillis();
        int n = Math.min(m.size(), slots.length());
        boolean nextTaken = false;
        for (int i = 0; i < n && r.rowCount < ROWS_MAX; i++) {
            String[] c = m.get(i);
            if (c[0].isEmpty()) continue;
            if (i > 0 && m.get(i - 1) == c) continue;                 // continuation of a lab already added
            int last = i;
            while (last + 1 < n && m.get(last + 1) == c) last++;
            long from = at(now, slots.getJSONArray(i).getString(0)), to = at(now, slots.getJSONArray(last).getString(1));
            int k = r.rowCount++;
            r.rowTime[k] = ampm(slots.getJSONArray(i).getString(0));
            r.rowName[k] = c[0].equals("LUNCH") ? "Lunch" : clean(c[0]);
            r.rowProf[k] = c[0].equals("LUNCH") ? "" : label(d, c[0]);
            r.rowEnd[k] = to;
            if (t >= to) r.rowState[k] = 0;
            else if (t >= from) r.rowState[k] = 1;
            else if (!nextTaken) { r.rowState[k] = 2; nextTaken = true; }
            else r.rowState[k] = 3;
        }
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
        r.headDay = now.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.US) + ", " + now.get(Calendar.DAY_OF_MONTH)
                + " " + now.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US);

        if (exam != null) {
            r.nowTitle = "TODAY";
            r.nowName = "Exam day";
            for (int i = 0; i < exam.length(); i++) r.nowProf += (i > 0 ? ", " : "") + clean(exam.getJSONArray(i).getString(0));
            later(d, now, start, slots, r);
            r.focusTitle = r.nowTitle;
            r.focus = r.nowName;
            r.focusProf = r.nowProf;
            return r;
        }
        if (hol == null && key(now).compareTo(start) >= 0 && m != null) {
            int n = Math.min(m.size(), slots.length());
            buildRows(now, m, slots, d, r);
            boolean hadClass = false;   // a class already finished today
            for (int i = 0; i < n; i++) {
                long from = at(now, slots.getJSONArray(i).getString(0)), to = at(now, slots.getJSONArray(i).getString(1));
                String[] c = m.get(i);
                if (c[0].isEmpty()) continue;
                if (t >= to) { hadClass = true; continue; }
                int last = i;
                while (last + 1 < n && m.get(last + 1) == c) last++;
                to = at(now, slots.getJSONArray(last).getString(1));
                boolean on = t >= from;
                r.until = r.redraw = on ? to : from;
                if (on) {
                    r.nowTitle = "NOW · till " + ampm(slots.getJSONArray(last).getString(1));
                    r.nowName = clean(c[0]);
                    r.nowProf = label(d, c[0]);
                    r.timerLabel = "ENDS IN";
                    r.focusTitle = r.nowTitle;
                    r.focus = clean(c[0]);
                    r.focusProf = r.nowProf;
                    boolean found = false;
                    for (int j = last + 1; j < n && !found; j++) {
                        if (m.get(j)[0].isEmpty()) continue;
                        setNext(d, r, m.get(j)[0], ampm(slots.getJSONArray(j).getString(0)));
                        found = true;
                    }
                    if (!found) later(d, now, start, slots, r);
                } else {
                    r.nowTitle = "TODAY";
                    r.nowName = hadClass ? "Break" : "Not started";
                    setNext(d, r, c[0], ampm(slots.getJSONArray(i).getString(0)));
                    r.timerLabel = "STARTS IN";
                    r.focusTitle = r.nextTitle;
                    r.focus = clean(c[0]);
                    r.focusProf = r.nextProf;
                }
                return r;
            }
        }
        r.nowTitle = "TODAY";
        if (hol != null && hol.equals("Sunday")) r.nowName = "Sunday off";
        else if (hol != null) { r.nowName = "Holiday"; r.nowProf = hol; }
        else if (key(now).compareTo(start) < 0) r.nowName = "Semester not started";
        else if (m == null) r.nowName = "No classes today";
        else r.nowName = "Classes over";
        later(d, now, start, slots, r);
        r.focusTitle = r.nextTitle;
        r.focus = r.nextName.isEmpty() ? r.nowName : r.nextName;
        r.focusProf = r.nextName.isEmpty() ? r.nowProf : r.nextProf;
        return r;
    }
}
