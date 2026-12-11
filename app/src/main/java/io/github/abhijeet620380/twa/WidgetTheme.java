package io.github.abhijeet620380.twa;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/**
 * Colour themes for the widget. A theme only decides colours, never what the text says.
 * The student's choice is saved per widget in SharedPreferences "widget" as "theme_<widgetId>".
 */
final class WidgetTheme {
    /** Theme ids in the order they appear on the choose-colour screen. */
    static final String[] IDS    = {"auto", "black", "white", "ocean", "forest", "sunset", "grape", "rose", "teal", "subject"};
    static final String[] LABELS = {"Auto", "Black", "White", "Ocean", "Forest", "Sunset", "Grape", "Rose", "Teal", "Subject colours"};
    /** The six colourful themes. "Subject colours" picks one of these from the class name. */
    static final String[] COLOURFUL = {"ocean", "forest", "sunset", "grape", "rose", "teal"};

    /** Everything the provider needs to paint one widget. */
    static final class Palette {
        int bg, cardNow, cardNext, rowCur, rowNext;   // drawable resources
        int text, sub, labNow, labNext, timer, divider, barNow, barNext;   // colours (ARGB)
        boolean light;                                // true = light background (White theme)
    }

    static String get(Context c, int widgetId) {
        SharedPreferences p = c.getSharedPreferences("widget", Context.MODE_PRIVATE);
        return p.getString("theme_" + widgetId, "auto");
    }

    /** Turns a theme id into a palette. "auto" follows the phone's dark/light mode; "subject" follows the class name. */
    static Palette resolve(Context c, String id, String subject) {
        if ("auto".equals(id)) {
            boolean dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            id = dark ? "black" : "white";
        }
        if ("subject".equals(id)) {
            // Same subject name always gives the same colour (hash of the text).
            int h = subject == null ? 0 : Math.abs(subject.trim().toUpperCase().hashCode());
            id = COLOURFUL[h % COLOURFUL.length];
        }
        Palette p = new Palette();
        switch (id) {
            case "white":
                p.bg = R.drawable.bg_white; p.cardNow = R.drawable.card_white_a; p.cardNext = R.drawable.card_white_b;
                p.rowCur = R.drawable.row_cur_dark; p.rowNext = R.drawable.row_next_dark;
                p.text = 0xFF14181F; p.sub = 0xFF5F6670; p.labNow = 0xFF0B8043; p.labNext = 0xFF1A5FB4; p.timer = 0xFF0B8043;
                p.divider = 0x26000000; p.barNow = 0xFF0B8043; p.barNext = 0xFF1A5FB4; p.light = true;
                return p;
            case "black":
                p.bg = R.drawable.bg_black; p.cardNow = R.drawable.card_black_a; p.cardNext = R.drawable.card_black_b;
                p.rowCur = R.drawable.row_cur_light; p.rowNext = R.drawable.row_next_light;
                p.text = 0xFFFFFFFF; p.sub = 0xFFA8A8AD; p.labNow = 0xFF4ADE80; p.labNext = 0xFF8AB4F8; p.timer = 0xFF4ADE80;
                p.divider = 0x33FFFFFF; p.barNow = 0xFF4ADE80; p.barNext = 0xFF8AB4F8;
                return p;
            default:   // the six colourful themes share the same light-on-dark text and dim glass cards
                p.bg = bgFor(id); p.cardNow = R.drawable.bg_card_dim; p.cardNext = R.drawable.bg_card_dim;
                p.rowCur = R.drawable.row_cur_light; p.rowNext = R.drawable.row_next_light;
                p.text = 0xFFFFFFFF; p.sub = 0xCCFFFFFF; p.labNow = 0xFFFFFFFF; p.labNext = 0xE6FFFFFF; p.timer = 0xFFFFFFFF;
                p.divider = 0x40FFFFFF; p.barNow = 0xFFFFFFFF; p.barNext = 0x80FFFFFF;
                return p;
        }
    }

    private static int bgFor(String id) {
        switch (id) {
            case "forest": return R.drawable.bg_forest;
            case "sunset": return R.drawable.bg_sunset;
            case "grape":  return R.drawable.bg_grape;
            case "rose":   return R.drawable.bg_rose;
            case "teal":   return R.drawable.bg_teal;
            default:       return R.drawable.bg_ocean;
        }
    }

    /** Swatch colours (start, end) for the choose-colour screen. */
    static int[] swatch(String id) {
        switch (id) {
            case "black":  return new int[]{0xFF0F0F10, 0xFF0F0F10};
            case "white":  return new int[]{0xFFFFFFFF, 0xFFFFFFFF};
            case "ocean":  return new int[]{0xFF0B3D91, 0xFF1E88E5};
            case "forest": return new int[]{0xFF0B3D2E, 0xFF2E8B57};
            case "sunset": return new int[]{0xFFB23A48, 0xFFF28C28};
            case "grape":  return new int[]{0xFF4A1D96, 0xFF8E44AD};
            case "rose":   return new int[]{0xFF9B1B4B, 0xFFE85D9A};
            case "teal":   return new int[]{0xFF00555A, 0xFF1FB5A5};
            case "subject":return new int[]{0xFF1E88E5, 0xFFE85D9A};
            default:       return new int[]{0xFFFFFFFF, 0xFF0F0F10};   // auto
        }
    }
}
