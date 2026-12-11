package io.github.abhijeet620380.twa;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The "Choose colour" screen. Opens when the widget is added, and again from the widget's
 * long-press menu on Android 12+. It saves two things per widget:
 *   theme_<widgetId> = auto | black | white | ocean | forest | sunset | grape | rose | teal | subject
 *   style_<widgetId> = big | cards | clean   (the design used when the widget is 4 columns x 2 rows)
 * It is built in code, so it needs no layout file.
 */
public class WidgetConfigActivity extends Activity {
    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private String theme = "auto", style = "big";
    private final View[] themeCells = new View[WidgetTheme.IDS.length];
    private final TextView[] styleBtns = new TextView[3];
    private static final String[] STYLE_IDS = {"big", "cards", "clean"};
    private static final String[] STYLE_NAMES = {"Big countdown", "Now and Next cards", "Clean card"};

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setResult(RESULT_CANCELED);                       // if the student backs out, the widget is not added
        Bundle x = getIntent().getExtras();
        if (x != null) widgetId = x.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }

        SharedPreferences p = getSharedPreferences("widget", Context.MODE_PRIVATE);
        theme = p.getString("theme_" + widgetId, "auto");
        style = p.getString("style_" + widgetId, "big");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(18), dp(20), dp(14));

        root.addView(text("Widget colour", 20, true, 0xFF14181F));
        root.addView(text("Pick a colour. You can change it later by long-pressing the widget (Android 12 and newer), or by removing and adding it again.", 12.5f, false, 0xFF5F6670));

        // ---- colour swatches, 2 per row ----
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        grid.setPadding(0, dp(12), 0, dp(6));
        for (int i = 0; i < WidgetTheme.IDS.length; i++) {
            final String id = WidgetTheme.IDS[i];
            int[] sw = WidgetTheme.swatch(id);
            TextView cell = new TextView(this);
            cell.setText(WidgetTheme.LABELS[i]);
            cell.setTextSize(13);
            cell.setTypeface(Typeface.DEFAULT_BOLD);
            cell.setGravity(Gravity.CENTER);
            cell.setTextColor(("white".equals(id) || "auto".equals(id)) ? 0xFF14181F : Color.WHITE);
            cell.setPadding(dp(8), dp(14), dp(8), dp(14));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0; lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            cell.setLayoutParams(lp);
            cell.setTag(sw);
            cell.setOnClickListener(v -> { theme = id; paint(); });
            themeCells[i] = cell;
            grid.addView(cell);
        }
        root.addView(grid);
        root.addView(text("Auto is white in light mode and black in dark mode. Subject colours gives every subject its own colour.", 11.5f, false, 0xFF5F6670));

        // ---- style for the 4 x 2 size ----
        root.addView(spaced(text("Design when the widget is 4 columns x 2 rows", 14, true, 0xFF14181F), 16));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) {
            final String id = STYLE_IDS[i];
            TextView t = new TextView(this);
            t.setText(STYLE_NAMES[i]);
            t.setTextSize(12);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(6), dp(10), dp(6), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), dp(6), dp(3), 0);
            t.setLayoutParams(lp);
            t.setOnClickListener(v -> { style = id; paint(); });
            styleBtns[i] = t;
            row.addView(t);
        }
        root.addView(row);

        Button ok = new Button(this);
        ok.setText("Done");
        ok.setOnClickListener(v -> save());
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ol.topMargin = dp(16);
        root.addView(ok, ol);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
        paint();
    }

    private TextView text(String s, float size, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private View spaced(View v, int topDp) {
        v.setPadding(0, dp(topDp), 0, 0);
        return v;
    }

    /** Redraws the selected swatch / style with a thick outline. */
    private void paint() {
        for (int i = 0; i < themeCells.length; i++) {
            int[] sw = (int[]) themeCells[i].getTag();
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, sw);
            g.setCornerRadius(dp(14));
            boolean on = WidgetTheme.IDS[i].equals(theme);
            g.setStroke(dp(on ? 3 : 1), on ? 0xFF1A73E8 : 0xFFCBD2DC);
            themeCells[i].setBackground(g);
        }
        for (int i = 0; i < 3; i++) {
            boolean on = STYLE_IDS[i].equals(style);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(10));
            g.setColor(on ? 0xFFE8F0FE : 0xFFF4F6FA);
            g.setStroke(dp(on ? 2 : 1), on ? 0xFF1A73E8 : 0xFFCBD2DC);
            styleBtns[i].setBackground(g);
            styleBtns[i].setTextColor(0xFF14181F);
            styleBtns[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private void save() {
        getSharedPreferences("widget", Context.MODE_PRIVATE).edit()
                .putString("theme_" + widgetId, theme).putString("style_" + widgetId, style).apply();
        // Tell the widget to redraw with the new colour right away.
        sendBroadcast(new Intent(this, NextClassWidget.class).setAction(NextClassWidget.TICK));
        Intent r = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        setResult(RESULT_OK, r);
        finish();
    }
}
