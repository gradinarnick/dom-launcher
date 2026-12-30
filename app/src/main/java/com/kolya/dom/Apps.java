package com.kolya.dom;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Установленные приложения и их значки в скруглённом квадрате. */
final class Apps {
    static final class App {
        String key, pkg, label;
        Bitmap icon;
        int category;
    }

    private static final Map<String, App> all = new LinkedHashMap<>();

    static synchronized void load(Context c) {
        all.clear();
        PackageManager pm = c.getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(i, 0);
        Collator col = Collator.getInstance();
        found.sort((a, b) -> col.compare(a.loadLabel(pm).toString(), b.loadLabel(pm).toString()));
        int size = Ui.dp(c, 60);
        for (ResolveInfo r : found) {
            if (r.activityInfo.packageName.equals(c.getPackageName())) continue;
            App a = new App();
            a.pkg = r.activityInfo.packageName;
            a.key = new ComponentName(a.pkg, r.activityInfo.name).flattenToString();
            a.label = r.loadLabel(pm).toString();
            a.icon = squircle(r.loadIcon(pm), size);
            a.category = r.activityInfo.applicationInfo.category;
            all.put(a.key, a);
        }
    }

    static synchronized App get(String key) { return all.get(key); }

    static synchronized List<App> list() { return new ArrayList<>(all.values()); }

    private static Bitmap squircle(Drawable d, int size) {
        Bitmap src = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas sc = new Canvas(src);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            int extra = size / 4;
            if (a.getBackground() != null) { a.getBackground().setBounds(-extra, -extra, size + extra, size + extra); a.getBackground().draw(sc); }
            if (a.getForeground() != null) { a.getForeground().setBounds(-extra, -extra, size + extra, size + extra); a.getForeground().draw(sc); }
        } else {
            sc.drawColor(0xFFFFFFFF);
            int in = size / 10;
            d.setBounds(in, in, size - in, size - in);
            d.draw(sc);
        }
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        float r = size * 0.23f;
        new Canvas(out).drawRoundRect(new RectF(0, 0, size, size), r, r, p);
        return out;
    }

    static void launch(Context c, String key) {
        try {
            c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(ComponentName.unflattenFromString(key))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (Exception e) {
            Toast.makeText(c, "Не открывается", Toast.LENGTH_SHORT).show();
        }
    }

    static String group(App a) {
        String p = a.pkg;
        if (p.contains("bible") || p.contains("mybible")) return "Учёба и Библия";
        if (p.contains("telegram") || p.contains("whatsapp") || p.contains("viber") || p.contains("messag") || p.contains("vkontakte") || p.contains("dialer") || p.contains("contacts")) return "Общение";
        if (p.contains("bank") || p.contains("wallet") || p.contains("pay")) return "Банки";
        switch (a.category) {
            case ApplicationInfo.CATEGORY_SOCIAL: return "Общение";
            case ApplicationInfo.CATEGORY_PRODUCTIVITY: return "Работа";
            case ApplicationInfo.CATEGORY_AUDIO:
            case ApplicationInfo.CATEGORY_VIDEO:
            case ApplicationInfo.CATEGORY_IMAGE: return "Медиа";
            case ApplicationInfo.CATEGORY_GAME: return "Игры";
            case ApplicationInfo.CATEGORY_MAPS: return "Дорога";
            default: return "Инструменты";
        }
    }
}
