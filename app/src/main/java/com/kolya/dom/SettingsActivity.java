package com.kolya.dom;

import android.app.Activity;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Один экран разрешений. */
public class SettingsActivity extends Activity {
    @Override protected void onResume() {
        super.onResume();
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 50), Ui.dp(this, 16), Ui.dp(this, 30));
        col.addView(Ui.text(this, "Дом", 32, true), Ui.fill(this, 8));
        RoleManager roles = getSystemService(RoleManager.class);
        item(col, R.drawable.ic_set_home, "Сделать домашним экраном", roles.isRoleHeld(RoleManager.ROLE_HOME),
                new Intent(Settings.ACTION_HOME_SETTINGS));
        String listeners = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        item(col, R.drawable.ic_set_notify, "Уведомления и счётчики", listeners != null && listeners.contains(getPackageName()),
                new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        String access = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        item(col, R.drawable.ic_set_gestures, "Свайпы сверху (спец. возможности)", access != null && access.contains(getPackageName()),
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        item(col, R.drawable.ic_brightness, "Яркость и поворот", Settings.System.canWrite(this),
                new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())));
        item(col, R.drawable.ic_dnd, "«Не беспокоить»", getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted(),
                new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(0xFF101522);
        s.addView(col);
        setContentView(s);
    }

    private void item(LinearLayout col, int icon, String name, boolean ok, Intent open) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.round(this, 0x22FFFFFF, 20));
        Ui.pad(row, 14);
        android.widget.ImageView i = Ui.icon(this, icon, 44, 9);
        i.setBackground(Ui.round(this, 0x662F6BFF, 14));
        row.addView(i);
        TextView t = Ui.text(this, name, 15, true);
        t.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(Ui.icon(this, ok ? R.drawable.ic_check : R.drawable.ic_forward, 26, 0));
        row.setOnClickListener(v -> startActivity(open));
        col.addView(row, Ui.fill(this, 6));
    }
}
