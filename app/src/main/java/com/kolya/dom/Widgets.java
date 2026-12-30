package com.kolya.dom;

import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.provider.AlarmClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;

/** Свои виджеты: часы, календарь, батарея. */
final class Widgets {
    static View make(Context c, String type) {
        LinearLayout box = Ui.column(c);
        box.setGravity(Gravity.CENTER);
        box.setBackground(Ui.round(c, type.equals("calendar") ? 0xE6FFFFFF : Ui.PANEL, 22));
        if (type.equals("clock")) {
            TextClock time = new TextClock(c);
            time.setFormat24Hour("HH:mm"); time.setFormat12Hour("h:mm");
            time.setTextSize(44); time.setTextColor(0xFFFFFFFF);
            time.setGravity(Gravity.CENTER);
            TextClock date = new TextClock(c);
            date.setFormat24Hour("EEEE, d MMM"); date.setFormat12Hour("EEEE, d MMM");
            date.setTextColor(0xCCFFFFFF); date.setGravity(Gravity.CENTER);
            box.addView(time); box.addView(date);
            box.setOnClickListener(v -> open(c, new Intent(AlarmClock.ACTION_SHOW_ALARMS)));
        } else if (type.equals("calendar")) {
            Calendar now = Calendar.getInstance();
            Locale ru = new Locale("ru");
            TextView m = dark(c, now.getDisplayName(Calendar.MONTH, Calendar.LONG_STANDALONE, ru), 14, 0xFFE5383B);
            TextView d = dark(c, String.valueOf(now.get(Calendar.DAY_OF_MONTH)), 48, 0xFF111111);
            TextView w = dark(c, now.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG_STANDALONE, ru), 14, 0xFF555555);
            box.addView(m); box.addView(d); box.addView(w);
            box.setOnClickListener(v -> open(c, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)));
        } else {
            int level = c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            box.addView(Ui.icon(c, R.drawable.ic_w_battery, 40, 2));
            TextView t = Ui.text(c, level + " %", 30, true);
            t.setGravity(Gravity.CENTER);
            box.addView(t);
            box.setOnClickListener(v -> open(c, new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)));
        }
        return box;
    }

    private static TextView dark(Context c, String s, float sp, int color) {
        TextView t = Ui.text(c, s, sp, true);
        t.setTextColor(color);
        t.setShadowLayer(0, 0, 0, 0);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private static void open(Context c, Intent i) {
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception ignored) { }
    }
}
