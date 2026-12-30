package com.kolya.dom;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

/** Свайп сверху: слева уведомления, справа пункт управления. */
public class PanelService extends AccessibilityService {
    private static PanelService self;
    private WindowManager wm;
    private View strip, panel;
    private boolean notifications, torch;

    @Override protected void onServiceConnected() {
        self = this;
        wm = getSystemService(WindowManager.class);
        strip = new View(this);
        final float[] down = new float[2];
        strip.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { down[0] = e.getRawX(); down[1] = e.getRawY(); }
            else if (e.getAction() == MotionEvent.ACTION_UP && e.getRawY() - down[1] > Ui.dp(this, 40))
                show(down[0] < getResources().getDisplayMetrics().widthPixels / 2f);
            return true;
        });
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, Ui.dp(this, 30),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP;
        wm.addView(strip, p);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(Intent i) {
        close();
        if (strip != null) wm.removeView(strip);
        strip = null;
        self = null;
        return false;
    }

    static void refreshNotifications() {
        if (self != null && self.panel != null && self.notifications) self.show(true);
    }

    private void close() {
        if (panel != null) wm.removeView(panel);
        panel = null;
    }

    private void show(boolean left) {
        close();
        notifications = left;
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 46), Ui.dp(this, 16), Ui.dp(this, 30));
        if (left) notificationCenter(col); else controlCenter(col);
        ScrollView s = new ScrollView(this) {
            private float y;
            @Override public boolean dispatchTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) y = e.getRawY();
                // Свайп вверх от нижней части закрывает панель.
                if (e.getAction() == MotionEvent.ACTION_UP && y - e.getRawY() > Ui.dp(getContext(), 80) && !canScrollVertically(1)) close();
                return super.dispatchTouchEvent(e);
            }
        };
        s.setFillViewport(true);
        s.setBackgroundColor(0x99101522);
        col.setOnClickListener(v -> close());
        s.addView(col);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_BLUR_BEHIND | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.setBlurBehindRadius(Ui.dp(this, 30));
        panel = s;
        wm.addView(s, p);
    }

    private void start(Intent i) {
        close();
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { Toast.makeText(this, "Не открывается", Toast.LENGTH_SHORT).show(); }
    }

    private View tile(int icon, String name, boolean on, Runnable click) {
        LinearLayout t = Ui.column(this);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(this, on ? Ui.BLUE : Ui.GLASS, 24));
        t.addView(Ui.icon(this, icon, 30, 0));
        TextView n = Ui.text(this, name, 11, false);
        n.setGravity(Gravity.CENTER);
        n.setMaxLines(1);
        t.addView(n);
        t.setOnClickListener(v -> click.run());
        return t;
    }

    private void tiles(LinearLayout col, View... views) {
        LinearLayout row = Ui.row(this);
        for (int i = 0; i < 4; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 78), 1);
            p.setMargins(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
            row.addView(i < views.length ? views[i] : new View(this), p);
        }
        col.addView(row);
    }

    private void slider(LinearLayout col, int icon, int max, int value, java.util.function.IntConsumer set) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.round(this, Ui.GLASS, 26));
        Ui.pad(row, 10);
        row.addView(Ui.icon(this, icon, 28, 0));
        SeekBar b = new SeekBar(this);
        b.setMax(max);
        b.setProgress(value);
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) { if (user) set.accept(v); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        row.addView(b, new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1));
        col.addView(row, Ui.fill(this, 5));
    }

    private boolean airplane() { return Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 1; }

    private void controlCenter(LinearLayout col) {
        AudioManager audio = getSystemService(AudioManager.class);
        NotificationManager nm = getSystemService(NotificationManager.class);
        boolean dnd = nm.getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
        boolean rotate = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
        tiles(col,
                tile(R.drawable.ic_airplane, "Авиарежим", airplane(), () -> start(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))),
                tile(R.drawable.ic_mobile_data, "Связь", false, () -> start(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))),
                tile(R.drawable.ic_wifi, "Wi-Fi", false, () -> start(new Intent(Settings.Panel.ACTION_WIFI))),
                tile(R.drawable.ic_bluetooth, "Bluetooth", false, () -> start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))));
        player(col);
        tiles(col,
                tile(R.drawable.ic_rotate_lock, "Поворот", !rotate, () -> {
                    if (!Settings.System.canWrite(this)) { start(new Intent(this, SettingsActivity.class)); return; }
                    Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, rotate ? 0 : 1);
                    show(false);
                }),
                tile(R.drawable.ic_dnd, "Не беспокоить", dnd, () -> {
                    if (!nm.isNotificationPolicyAccessGranted()) { start(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); return; }
                    nm.setInterruptionFilter(dnd ? NotificationManager.INTERRUPTION_FILTER_ALL : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                    col.postDelayed(() -> { if (panel != null) show(false); }, 300);
                }),
                tile(R.drawable.ic_flashlight, "Фонарик", torch, this::flashlight),
                tile(R.drawable.ic_cast, "Трансляция", false, () -> start(new Intent(Settings.ACTION_CAST_SETTINGS))));
        int brightness = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
        slider(col, R.drawable.ic_brightness, 255, brightness, v -> {
            if (Settings.System.canWrite(this))
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(2, v));
        });
        slider(col, R.drawable.ic_volume, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
                audio.getStreamVolume(AudioManager.STREAM_MUSIC),
                v -> audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0));
        tiles(col,
                tile(R.drawable.ic_timer, "Таймер", false, () -> start(new Intent(AlarmClock.ACTION_SHOW_TIMERS))),
                tile(R.drawable.ic_calculator, "Калькулятор", false, () -> start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))),
                tile(R.drawable.ic_camera, "Камера", false, () -> start(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))),
                tile(R.drawable.ic_record, "Снимок", false, () -> { close(); strip.postDelayed(() -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT), 400); }));
        tiles(col,
                tile(R.drawable.ic_battery_saver, "Батарея", false, () -> start(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))),
                tile(R.drawable.ic_set_about, "Настройки", false, () -> start(new Intent(Settings.ACTION_SETTINGS))),
                tile(R.drawable.ic_rotate_lock, "Блокировка", false, () -> { close(); performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN); }),
                tile(R.drawable.ic_power, "Питание", false, () -> { close(); performGlobalAction(GLOBAL_ACTION_POWER_DIALOG); }));
    }

    private void flashlight() {
        try {
            CameraManager cm = getSystemService(CameraManager.class);
            for (String id : cm.getCameraIdList()) {
                Boolean has = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (has != null && has) {
                    cm.setTorchMode(id, !torch);
                    torch = !torch;
                    show(false);
                    return;
                }
            }
        } catch (Exception e) { Toast.makeText(this, "Фонарик занят", Toast.LENGTH_SHORT).show(); }
    }

    private void player(LinearLayout col) {
        MediaController m = null;
        try {
            for (MediaController c : getSystemService(MediaSessionManager.class)
                    .getActiveSessions(new ComponentName(this, NotifyService.class))) { m = c; break; }
        } catch (SecurityException ignored) { }
        if (m == null) return;
        MediaController mc = m;
        MediaMetadata d = mc.getMetadata();
        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.round(this, Ui.GLASS, 26));
        Ui.pad(box, 14);
        String title = d == null ? null : d.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = d == null ? null : d.getString(MediaMetadata.METADATA_KEY_ARTIST);
        box.addView(Ui.text(this, title == null ? "Музыка" : title, 16, true));
        if (artist != null) box.addView(Ui.text(this, artist, 13, false));
        boolean playing = mc.getPlaybackState() != null && mc.getPlaybackState().getState() == PlaybackState.STATE_PLAYING;
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER);
        int[] icons = {R.drawable.ic_prev, playing ? R.drawable.ic_pause : R.drawable.ic_play, R.drawable.ic_next};
        Runnable[] acts = {
                () -> mc.getTransportControls().skipToPrevious(),
                () -> { if (playing) mc.getTransportControls().pause(); else mc.getTransportControls().play(); },
                () -> mc.getTransportControls().skipToNext()};
        for (int i = 0; i < 3; i++) {
            View b = Ui.icon(this, icons[i], 56, 12);
            Runnable a = acts[i];
            b.setOnClickListener(v -> { a.run(); v.postDelayed(() -> { if (panel != null) show(notifications); }, 350); });
            row.addView(b);
        }
        box.addView(row);
        col.addView(box, Ui.fill(this, 5));
    }

    private void notificationCenter(LinearLayout col) {
        TextClock time = new TextClock(this);
        time.setFormat24Hour("HH:mm");
        time.setTextSize(68);
        time.setTextColor(0xFFFFFFFF);
        time.setGravity(Gravity.CENTER);
        col.addView(time);
        TextClock date = new TextClock(this);
        date.setFormat24Hour("EEEE, d MMMM"); date.setFormat12Hour("EEEE, d MMMM");
        date.setTextColor(0xFFFFFFFF);
        date.setGravity(Gravity.CENTER);
        col.addView(date);
        player(col);
        if (NotifyService.self == null) {
            TextView t = Ui.text(this, "Включи доступ к уведомлениям в настройках «Дома»", 15, true);
            t.setOnClickListener(v -> start(new Intent(this, SettingsActivity.class)));
            col.addView(t, Ui.fill(this, 14));
            return;
        }
        PackageManager pm = getPackageManager();
        boolean any = false;
        for (StatusBarNotification n : NotifyService.visible()) {
            Notification x = n.getNotification();
            CharSequence title = x.extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence text = x.extras.getCharSequence(Notification.EXTRA_TEXT);
            if (title == null && text == null) continue;
            any = true;
            String app = n.getPackageName();
            try { app = pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString(); } catch (Exception ignored) { }
            LinearLayout card = Ui.column(this);
            card.setBackground(Ui.round(this, Ui.GLASS, 20));
            Ui.pad(card, 14);
            card.addView(Ui.text(this, app, 11, false));
            if (title != null) card.addView(Ui.text(this, title, 15, true));
            if (text != null) { TextView t = Ui.text(this, text, 14, false); t.setMaxLines(4); card.addView(t); }
            card.setOnClickListener(v -> {
                close();
                try { if (x.contentIntent != null) x.contentIntent.send(); } catch (PendingIntent.CanceledException ignored) { }
                if (n.isClearable() && NotifyService.self != null) NotifyService.self.cancelNotification(n.getKey());
            });
            card.setOnLongClickListener(v -> {
                if (n.isClearable() && NotifyService.self != null) NotifyService.self.cancelNotification(n.getKey());
                return true;
            });
            col.addView(card, Ui.fill(this, 5));
        }
        TextView clear = Ui.text(this, any ? "Очистить всё" : "Уведомлений нет", 15, true);
        clear.setGravity(Gravity.CENTER);
        clear.setBackground(Ui.round(this, Ui.GLASS, 20));
        Ui.pad(clear, 12);
        if (any) clear.setOnClickListener(v -> { if (NotifyService.self != null) NotifyService.self.cancelAllNotifications(); });
        col.addView(clear, Ui.fill(this, 10));
    }
}
