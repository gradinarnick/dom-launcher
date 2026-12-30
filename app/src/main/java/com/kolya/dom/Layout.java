package com.kolya.dom;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Расстановка: страницы 4×6 и док. Хранится в SharedPreferences как JSON. */
final class Layout {
    static final int COLS = 4, ROWS = 6, DOCK = 4;

    static final class Item {
        String type;              // app, folder, clock, calendar, battery, system
        String key = "", name = "";
        List<String> apps = new ArrayList<>();
        int pos, w = 1, h = 1, widgetId;

        static Item app(String key, int pos) {
            Item i = new Item();
            i.type = "app"; i.key = key; i.pos = pos;
            return i;
        }
    }

    final List<List<Item>> pages = new ArrayList<>();
    final List<Item> dock = new ArrayList<>();

    static Layout load(Context c) {
        Layout l = new Layout();
        String s = c.getSharedPreferences("dom", 0).getString("layout", null);
        if (s != null) {
            try {
                JSONObject o = new JSONObject(s);
                JSONArray p = o.getJSONArray("pages");
                for (int i = 0; i < p.length(); i++) l.pages.add(read(p.getJSONArray(i)));
                l.dock.addAll(read(o.getJSONArray("dock")));
            } catch (Exception e) { l.pages.clear(); l.dock.clear(); }
        }
        if (l.pages.isEmpty()) l.defaults();
        return l;
    }

    private void defaults() {
        List<Item> first = new ArrayList<>();
        Item clock = new Item(); clock.type = "clock"; clock.pos = 0; clock.w = 2; clock.h = 2; first.add(clock);
        Item cal = new Item(); cal.type = "calendar"; cal.pos = 2; cal.w = 2; cal.h = 2; first.add(cal);
        String[] dockHints = {"dialer", "messaging", "chrome", "camera"};
        Set<String> used = new HashSet<>();
        for (String hint : dockHints)
            for (Apps.App a : Apps.list())
                if (a.pkg.toLowerCase().contains(hint)) { dock.add(Item.app(a.key, dock.size())); used.add(a.key); break; }
        int pos = 8;
        for (Apps.App a : Apps.list()) {
            if (pos >= COLS * ROWS) break;
            if (!used.contains(a.key)) first.add(Item.app(a.key, pos++));
        }
        pages.add(first);
    }

    void save(Context c) {
        try {
            JSONArray p = new JSONArray();
            for (List<Item> page : pages) p.put(write(page));
            c.getSharedPreferences("dom", 0).edit()
                    .putString("layout", new JSONObject().put("pages", p).put("dock", write(dock)).toString()).apply();
        } catch (Exception ignored) { }
    }

    private static List<Item> read(JSONArray a) throws Exception {
        List<Item> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            Item t = new Item();
            t.type = o.getString("t"); t.key = o.optString("k"); t.name = o.optString("n");
            t.pos = o.getInt("p"); t.w = o.optInt("w", 1); t.h = o.optInt("h", 1); t.widgetId = o.optInt("id");
            JSONArray f = o.optJSONArray("a");
            if (f != null) for (int j = 0; j < f.length(); j++) t.apps.add(f.getString(j));
            out.add(t);
        }
        return out;
    }

    private static JSONArray write(List<Item> items) throws Exception {
        JSONArray a = new JSONArray();
        for (Item t : items) {
            JSONObject o = new JSONObject().put("t", t.type).put("k", t.key).put("n", t.name)
                    .put("p", t.pos).put("w", t.w).put("h", t.h).put("id", t.widgetId);
            if (!t.apps.isEmpty()) o.put("a", new JSONArray(t.apps));
            a.put(o);
        }
        return a;
    }

    static Item at(List<Item> page, int pos) {
        int x = pos % COLS, y = pos / COLS;
        for (Item i : page) {
            int ix = i.pos % COLS, iy = i.pos / COLS;
            if (x >= ix && x < ix + i.w && y >= iy && y < iy + i.h) return i;
        }
        return null;
    }

    static int free(List<Item> page, int w, int h) {
        for (int y = 0; y + h <= ROWS; y++)
            next:
            for (int x = 0; x + w <= COLS; x++) {
                for (int dy = 0; dy < h; dy++)
                    for (int dx = 0; dx < w; dx++)
                        if (at(page, (y + dy) * COLS + x + dx) != null) continue next;
                return y * COLS + x;
            }
        return -1;
    }

    /** Ставит элемент на первую свободную клетку начиная с указанной страницы. */
    int add(Item item, int from) {
        for (int p = Math.max(0, from); ; p++) {
            if (p >= pages.size()) pages.add(new ArrayList<>());
            int pos = free(pages.get(p), item.w, item.h);
            if (pos >= 0) { item.pos = pos; pages.get(p).add(item); return p; }
        }
    }

    void remove(Item item) {
        dock.remove(item);
        for (List<Item> p : pages) p.remove(item);
    }
}
