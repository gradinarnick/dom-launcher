package com.kolya.dom;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.Animation;
import android.view.animation.RotateAnimation;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int PICK_WIDGET = 1, SETUP_WIDGET = 2;
    private Layout layout;
    private FrameLayout root;
    private Pager pager;
    private Grid dock;
    private TextView dots, done;
    private View overlay;
    private boolean editing;
    private Layout.Item dragged;
    private AppWidgetHost host;

    private final BroadcastReceiver changed = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!"com.kolya.dom.BADGES".equals(i.getAction())) Apps.load(c);
            render();
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        host = new AppWidgetHost(this, 1024);
        Apps.load(this);
        layout = Layout.load(this);
        build();
        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(changed, f, Context.RECEIVER_EXPORTED);
        registerReceiver(changed, new IntentFilter("com.kolya.dom.BADGES"), Context.RECEIVER_NOT_EXPORTED);
        if (!getSharedPreferences("dom", 0).getBoolean("welcomed", false)) {
            getSharedPreferences("dom", 0).edit().putBoolean("welcomed", true).apply();
            startActivity(new Intent(this, SettingsActivity.class));
        }
    }

    @Override protected void onDestroy() { unregisterReceiver(changed); super.onDestroy(); }
    @Override protected void onStart() { super.onStart(); host.startListening(); }
    @Override protected void onStop() { host.stopListening(); super.onStop(); }
    @Override protected void onResume() { super.onResume(); render(); }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        closeOverlay();
        setEditing(false);
        pager.go(1, true);
    }

    @Override public void onBackPressed() {
        if (overlay != null) closeOverlay();
        else if (editing) setEditing(false);
        else pager.go(1, true);
    }

    private void build() {
        root = new FrameLayout(this);
        LinearLayout col = Ui.column(this);
        pager = new Pager(this);
        col.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1));
        dots = Ui.text(this, "", 13, true);
        dots.setGravity(Gravity.CENTER);
        dots.setBackground(Ui.round(this, Ui.GLASS, 14));
        dots.setPadding(Ui.dp(this, 14), Ui.dp(this, 5), Ui.dp(this, 14), Ui.dp(this, 5));
        dots.setOnClickListener(v -> search());
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-2, -2);
        dp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(dots, dp);
        dock = new Grid(this, Layout.DOCK, 1);
        dock.setBackground(Ui.round(this, Ui.GLASS, 34));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 96));
        lp.setMargins(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 6));
        col.addView(dock, lp);
        root.addView(col);
        done = Ui.text(this, "Готово", 15, true);
        done.setBackground(Ui.round(this, Ui.BLUE, 18));
        done.setPadding(Ui.dp(this, 18), Ui.dp(this, 7), Ui.dp(this, 18), Ui.dp(this, 7));
        done.setOnClickListener(v -> setEditing(false));
        done.setVisibility(View.GONE);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        fp.setMargins(0, Ui.dp(this, 36), Ui.dp(this, 14), 0);
        root.addView(done, fp);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars());
            col.setPadding(0, s.top, 0, s.bottom);
            return in;
        });
        setContentView(root);
        pager.onSwipeDown = this::search;
        pager.onPage = p -> updateDots();
        pager.page = 1;
    }

    private void updateDots() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < pager.getChildCount(); i++) s.append(i == pager.page ? "● " : "○ ");
        dots.setText(s.toString().trim());
    }

    private void setEditing(boolean on) {
        if (editing == on) return;
        editing = on;
        done.setVisibility(on ? View.VISIBLE : View.GONE);
        render();
    }

    private void render() {
        if (pager == null) return;
        int keep = pager.page;
        pager.removeAllViews();
        pager.addView(today());
        for (int p = 0; p < layout.pages.size(); p++) pager.addView(homePage(p));
        pager.addView(library());
        pager.page = Math.min(keep, pager.getChildCount() - 1);
        dock.removeAllViews();
        for (Layout.Item i : layout.dock) dock.put(cell(i, false), i.pos, 1, 1);
        dock.setOnDragListener((v, e) -> drag((Grid) v, layout.dock, e));
        updateDots();
    }

    private View homePage(int index) {
        List<Layout.Item> page = layout.pages.get(index);
        Grid g = new Grid(this, Layout.COLS, Layout.ROWS);
        for (Layout.Item i : page) {
            View v = cell(i, true);
            if (v != null) g.put(v, i.pos, i.w, i.h);
        }
        g.setOnDragListener((v, e) -> drag((Grid) v, page, e));
        g.setOnLongClickListener(v -> { if (editing) emptyMenu(); else setEditing(true); return true; });
        g.setOnClickListener(v -> { if (editing) setEditing(false); });
        return g;
    }

    private View cell(Layout.Item item, boolean label) {
        View v;
        if (item.type.equals("app")) {
            Apps.App a = Apps.get(item.key);
            if (a == null) return new View(this);
            v = appView(a, label);
            v.setOnClickListener(x -> { if (editing) removeMenu(item); else Apps.launch(this, a.key); });
        } else if (item.type.equals("folder")) {
            v = folderView(item, label);
            v.setOnClickListener(x -> openFolder(item));
        } else if (item.type.equals("system")) {
            AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(item.widgetId);
            if (info == null) return new View(this);
            FrameLayout f = new FrameLayout(this);
            f.addView(host.createView(getApplicationContext(), item.widgetId, info));
            if (editing) {
                View cover = new View(this);
                cover.setOnClickListener(x -> removeMenu(item));
                cover.setOnLongClickListener(x -> startDrag(f, item));
                f.addView(cover);
            }
            v = f;
        } else {
            FrameLayout f = new FrameLayout(this);
            View w = Widgets.make(this, item.type);
            if (editing) w.setOnClickListener(x -> removeMenu(item));
            w.setOnLongClickListener(x -> startDrag(f, item));
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
            p.setMargins(Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7));
            f.addView(w, p);
            v = f;
        }
        View target = v;
        if (item.type.equals("app") || item.type.equals("folder") || item.type.equals("system"))
            v.setOnLongClickListener(x -> startDrag(target, item));
        if (editing) {
            RotateAnimation r = new RotateAnimation(-1.6f, 1.6f, Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
            r.setDuration(120); r.setRepeatMode(Animation.REVERSE); r.setRepeatCount(Animation.INFINITE);
            v.startAnimation(r);
        }
        return v;
    }

    private View appView(Apps.App a, boolean label) {
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER);
        FrameLayout f = new FrameLayout(this);
        ImageView icon = new ImageView(this);
        icon.setImageBitmap(a.icon);
        f.addView(icon, new FrameLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 60), Gravity.CENTER));
        int n = NotifyService.count(a.pkg);
        if (n > 0) {
            TextView badge = Ui.text(this, String.valueOf(n), 11, true);
            badge.setGravity(Gravity.CENTER);
            badge.setMinWidth(Ui.dp(this, 20));
            badge.setBackground(Ui.round(this, 0xFFE5383B, 10));
            badge.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            f.addView(badge, new FrameLayout.LayoutParams(-2, Ui.dp(this, 20), Gravity.TOP | Gravity.END));
        }
        box.addView(f, new LinearLayout.LayoutParams(Ui.dp(this, 70), Ui.dp(this, 66)));
        if (label) box.addView(caption(a.label));
        return box;
    }

    private TextView caption(String s) {
        TextView t = Ui.text(this, s, 12, false);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        return t;
    }

    private View folderView(Layout.Item item, boolean label) {
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER);
        Grid mini = new Grid(this, 3, 3);
        mini.setBackground(Ui.round(this, Ui.GLASS, 15));
        for (int i = 0; i < Math.min(9, item.apps.size()); i++) {
            Apps.App a = Apps.get(item.apps.get(i));
            if (a == null) continue;
            ImageView v = new ImageView(this);
            v.setImageBitmap(a.icon);
            Ui.pad(v, 1);
            mini.put(v, i, 1, 1);
        }
        box.addView(mini, new LinearLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 60)));
        if (label) box.addView(caption(item.name));
        return box;
    }

    private boolean startDrag(View v, Layout.Item item) {
        dragged = item;
        setEditingQuietly();
        v.startDragAndDrop(ClipData.newPlainText("item", ""), new View.DragShadowBuilder(v), null, 0);
        return true;
    }

    private void setEditingQuietly() {
        editing = true;
        done.setVisibility(View.VISIBLE);
    }

    private long lastTurn;

    private boolean drag(Grid g, List<Layout.Item> list, DragEvent e) {
        if (dragged == null) return true;
        if (e.getAction() == DragEvent.ACTION_DRAG_LOCATION && g != dock) {
            // У края экрана перелистываем страницу.
            long now = System.currentTimeMillis();
            int edge = Ui.dp(this, 28);
            if (now - lastTurn > 700) {
                if (e.getX() > g.getWidth() - edge) {
                    if (pager.page == pager.getChildCount() - 2) {
                        layout.pages.add(new ArrayList<>());
                        pager.addView(homePage(layout.pages.size() - 1), pager.getChildCount() - 1);
                    }
                    pager.go(pager.page + 1, true); lastTurn = now;
                } else if (e.getX() < edge && pager.page > 1) { pager.go(pager.page - 1, true); lastTurn = now; }
            }
        }
        if (e.getAction() == DragEvent.ACTION_DROP) {
            drop(g, list, e.getX(), e.getY());
        } else if (e.getAction() == DragEvent.ACTION_DRAG_ENDED && g == dock) {
            dragged = null;
            dock.post(() -> {
                layout.pages.removeIf(List::isEmpty);
                if (layout.pages.isEmpty()) layout.pages.add(new ArrayList<>());
                layout.save(this);
                render();
            });
        }
        return true;
    }

    private void drop(Grid g, List<Layout.Item> list, float x, float y) {
        Layout.Item item = dragged;
        int pos = g.cellAt(x, y);
        boolean inDock = g == dock;
        if (inDock && (item.w > 1 || item.h > 1)) return;
        Layout.Item there = null;
        if (inDock) { for (Layout.Item i : list) if (i.pos == pos) there = i; }
        else there = Layout.at(list, pos);
        if (there == item) return;
        if (there != null && item.type.equals("app") && g.centre(x, y)) {
            if (there.type.equals("app")) {
                there.type = "folder";
                there.name = "Папка";
                there.apps.add(there.key);
                there.apps.add(item.key);
                there.key = "";
                layout.remove(item);
                return;
            }
            if (there.type.equals("folder")) { there.apps.add(item.key); layout.remove(item); return; }
        }
        if (there != null) {
            // Меняем местами только одинаковые по размеру.
            if (there.w != item.w || there.h != item.h) return;
            List<Layout.Item> from = layout.dock.contains(item) ? layout.dock : null;
            for (List<Layout.Item> p : layout.pages) if (p.contains(item)) from = p;
            if (from == null) return;
            int old = item.pos;
            from.remove(item); list.remove(there);
            item.pos = there.pos; there.pos = old;
            list.add(item); from.add(there);
            return;
        }
        if (!inDock) {
            int cx = Math.min(pos % Layout.COLS, Layout.COLS - item.w), cy = Math.min(pos / Layout.COLS, Layout.ROWS - item.h);
            pos = cy * Layout.COLS + cx;
            for (int dy = 0; dy < item.h; dy++)
                for (int dx = 0; dx < item.w; dx++) {
                    Layout.Item o = Layout.at(list, pos + dy * Layout.COLS + dx);
                    if (o != null && o != item) return;
                }
        }
        layout.remove(item);
        item.pos = pos;
        list.add(item);
    }

    private void removeMenu(Layout.Item item) {
        List<String> names = new ArrayList<>();
        names.add("Убрать со стола");
        boolean app = item.type.equals("app");
        if (app) { names.add("О приложении"); names.add("Удалить с телефона"); }
        new AlertDialog.Builder(this).setItems(names.toArray(new String[0]), (d, which) -> {
            if (which == 0) {
                if (item.type.equals("system")) host.deleteAppWidgetId(item.widgetId);
                layout.remove(item);
                layout.save(this);
                render();
                return;
            }
            Apps.App a = Apps.get(item.key);
            if (a == null) return;
            Uri u = Uri.parse("package:" + a.pkg);
            startActivity(new Intent(which == 1 ? Settings.ACTION_APPLICATION_DETAILS_SETTINGS : Intent.ACTION_DELETE, u));
        }).show();
    }

    private void emptyMenu() {
        String[] names = {"Часы", "Календарь", "Батарея", "Виджет другого приложения", "Обои", "Настройки «Дома»"};
        new AlertDialog.Builder(this).setTitle("Добавить").setItems(names, (d, which) -> {
            if (which < 3) {
                Layout.Item i = new Layout.Item();
                i.type = new String[]{"clock", "calendar", "battery"}[which];
                i.w = 2; i.h = 2;
                int p = layout.add(i, pager.page - 1);
                layout.save(this);
                render();
                pager.post(() -> pager.go(p + 1, true));
            } else if (which == 3) {
                int id = host.allocateAppWidgetId();
                startActivityForResult(new Intent(AppWidgetManager.ACTION_APPWIDGET_PICK)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), PICK_WIDGET);
            } else if (which == 4) {
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Обои"));
            } else startActivity(new Intent(this, SettingsActivity.class));
        }).show();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        int id = data == null ? -1 : data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
        if (id < 0) return;
        if (res != RESULT_OK) { host.deleteAppWidgetId(id); return; }
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id);
        if (info == null) return;
        if (req == PICK_WIDGET && info.configure != null) {
            try { host.startAppWidgetConfigureActivityForResult(this, id, 0, SETUP_WIDGET, null); return; }
            catch (Exception ignored) { }
        }
        Layout.Item i = new Layout.Item();
        i.type = "system"; i.widgetId = id;
        float cw = getResources().getDisplayMetrics().widthPixels / (float) Layout.COLS;
        i.w = Math.max(1, Math.min(Layout.COLS, (int) Math.ceil(info.minWidth / cw)));
        i.h = Math.max(1, Math.min(4, (int) Math.ceil(info.minHeight / (cw * 1.1f))));
        layout.add(i, Math.max(0, pager.page - 1));
        layout.save(this);
        render();
    }

    private void showOverlay(View v) {
        closeOverlay();
        overlay = v;
        v.setClickable(true);
        v.setAlpha(0);
        root.addView(v);
        v.animate().alpha(1).setDuration(180);
    }

    private void closeOverlay() {
        if (overlay == null) return;
        root.removeView(overlay);
        overlay = null;
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
    }

    private void openFolder(Layout.Item item) {
        LinearLayout bg = Ui.column(this);
        bg.setGravity(Gravity.CENTER);
        bg.setBackgroundColor(0xB0000000);
        bg.setOnClickListener(v -> closeOverlay());
        EditText name = new EditText(this);
        name.setText(item.name);
        name.setTextColor(0xFFFFFFFF);
        name.setTextSize(28);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        name.setBackground(null);
        name.addTextChangedListener(watch(s -> { item.name = s; layout.save(this); }));
        bg.addView(name, Ui.fill(this, 10));
        Grid g = new Grid(this, 3, Math.max(3, (item.apps.size() + 2) / 3));
        g.setBackground(Ui.round(this, Ui.GLASS, 30));
        int n = 0;
        for (String key : item.apps) {
            Apps.App a = Apps.get(key);
            if (a == null) continue;
            View v = appView(a, true);
            v.setOnClickListener(x -> { closeOverlay(); Apps.launch(this, key); });
            v.setOnLongClickListener(x -> {
                item.apps.remove(key);
                layout.add(Layout.Item.app(key, 0), Math.max(0, pager.page - 1));
                if (item.apps.isEmpty()) layout.remove(item);
                layout.save(this);
                closeOverlay();
                render();
                return true;
            });
            g.put(v, n++, 1, 1);
        }
        bg.addView(g, new LinearLayout.LayoutParams(Ui.dp(this, 320), Ui.dp(this, 110) * g.rows));
        TextView hint = Ui.text(this, "Долгое нажатие вынимает значок из папки", 12, false);
        hint.setGravity(Gravity.CENTER);
        bg.addView(hint, Ui.fill(this, 12));
        showOverlay(bg);
    }

    private interface Text { void on(String s); }

    private static TextWatcher watch(Text t) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { t.on(s.toString()); }
            @Override public void afterTextChanged(Editable s) { }
        };
    }

    private EditText searchField(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(0x99FFFFFF);
        e.setTextColor(0xFFFFFFFF);
        e.setSingleLine(true);
        e.setBackground(Ui.round(this, Ui.GLASS, 18));
        Ui.pad(e, 12);
        e.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        e.setCompoundDrawablePadding(Ui.dp(this, 8));
        return e;
    }

    private void fillList(LinearLayout out, String query) {
        out.removeAllViews();
        String q = query.trim().toLowerCase();
        String calc = Calc.eval(q);
        if (calc != null) out.addView(Ui.text(this, "= " + calc, 30, true), Ui.fill(this, 10));
        int n = 0;
        for (Apps.App a : Apps.list()) {
            if (!q.isEmpty() && !a.label.toLowerCase().contains(q)) continue;
            LinearLayout row = Ui.row(this);
            ImageView i = new ImageView(this);
            i.setImageBitmap(a.icon);
            row.addView(i, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
            TextView t = Ui.text(this, a.label, 16, false);
            t.setPadding(Ui.dp(this, 14), 0, 0, 0);
            row.addView(t);
            row.setOnClickListener(v -> { closeOverlay(); Apps.launch(this, a.key); });
            row.setOnLongClickListener(v -> {
                int p = layout.add(Layout.Item.app(a.key, 0), 0);
                layout.save(this);
                closeOverlay();
                render();
                pager.post(() -> pager.go(p + 1, true));
                return true;
            });
            out.addView(row, Ui.fill(this, 6));
            if (!q.isEmpty() && ++n >= 12) break;
        }
        if (!q.isEmpty()) {
            TextView web = Ui.text(this, "Искать «" + query + "» в интернете", 15, true);
            web.setOnClickListener(v -> {
                closeOverlay();
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))); }
                catch (Exception ignored) { }
            });
            out.addView(web, Ui.fill(this, 12));
        }
    }

    private void search() {
        LinearLayout bg = Ui.column(this);
        bg.setBackgroundColor(0xE6101522);
        bg.setPadding(Ui.dp(this, 16), Ui.dp(this, 44), Ui.dp(this, 16), 0);
        EditText field = searchField("Поиск");
        bg.addView(field);
        LinearLayout list = Ui.column(this);
        ScrollView s = new ScrollView(this);
        s.addView(list);
        bg.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        field.addTextChangedListener(watch(q -> fillList(list, q)));
        fillList(list, "");
        showOverlay(bg);
        field.requestFocus();
        field.postDelayed(() -> getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(field, 0), 120);
    }

    private View today() {
        ScrollView s = new ScrollView(this);
        LinearLayout col = Ui.column(this);
        Ui.pad(col, 12);
        for (String type : new String[]{"clock", "calendar", "battery"}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Ui.dp(this, 160));
            p.setMargins(0, 0, 0, Ui.dp(this, 12));
            col.addView(Widgets.make(this, type), p);
        }
        s.addView(col);
        return s;
    }

    private View library() {
        ScrollView s = new ScrollView(this);
        LinearLayout col = Ui.column(this);
        Ui.pad(col, 10);
        TextView find = Ui.text(this, "Библиотека приложений", 15, true);
        find.setGravity(Gravity.CENTER);
        find.setBackground(Ui.round(this, Ui.GLASS, 18));
        Ui.pad(find, 12);
        find.setOnClickListener(v -> search());
        col.addView(find, Ui.fill(this, 4));
        Map<String, List<Apps.App>> groups = new LinkedHashMap<>();
        for (Apps.App a : Apps.list()) groups.computeIfAbsent(Apps.group(a), k -> new ArrayList<>()).add(a);
        for (Map.Entry<String, List<Apps.App>> e : groups.entrySet()) {
            col.addView(Ui.text(this, e.getKey(), 14, true), Ui.fill(this, 8));
            List<Apps.App> apps = e.getValue();
            Grid g = new Grid(this, 4, (apps.size() + 3) / 4);
            g.setBackground(Ui.round(this, Ui.PANEL, 24));
            for (int i = 0; i < apps.size(); i++) {
                Apps.App a = apps.get(i);
                View v = appView(a, true);
                v.setOnClickListener(x -> Apps.launch(this, a.key));
                v.setOnLongClickListener(x -> {
                    int p = layout.add(Layout.Item.app(a.key, 0), 0);
                    layout.save(this);
                    render();
                    pager.post(() -> pager.go(p + 1, true));
                    return true;
                });
                g.put(v, i, 1, 1);
            }
            col.addView(g, new LinearLayout.LayoutParams(-1, Ui.dp(this, 100) * g.rows));
        }
        s.addView(col);
        return s;
    }
}
