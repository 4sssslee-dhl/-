package kr.studiodhl.todo.phone;
import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Instances;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.*;
import kr.studiodhl.todo.core.Item;

/** 할 일은 이 휴대폰에만 저장한다. 완료한 것은 다음 날 사라지고, 못 한 것은 남는다. */
final class Store {
    static volatile int version = 1;
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("todo", 0); }
    static synchronized List<Item> todos(Context c) {
        List<Item> l = Item.load(sp(c).getString("items", "")); String today = LocalDate.now().toString();
        if (l.removeIf(i -> i.done && !i.day.equals(today))) save(c, l); return l;
    }
    private static void save(Context c, List<Item> l) { sp(c).edit().putString("items", Item.save(l)).apply(); version++; }
    static synchronized void add(Context c, String text) { List<Item> l = todos(c); long id = System.currentTimeMillis(); for (Item i : l) id = Math.max(id, i.id + 1); l.add(new Item(id, text, false, false)); save(c, l); }
    static synchronized void mark(Context c, long id, boolean done) { if (Ms.mark(c, id, done)) return; List<Item> l = todos(c); for (Item i : l) if (i.id == id && i.done != done) { i.done = done; i.day = done ? LocalDate.now().toString() : ""; save(c, l); return; } }
    static synchronized void remove(Context c, long id) { List<Item> l = todos(c); if (l.removeIf(i -> i.id == id)) save(c, l); }
    static boolean calendar(Context c) { return sp(c).getBoolean("cal", false) && c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED; }
    static void calendar(Context c, boolean on) { sp(c).edit().putBoolean("cal", on).apply(); version++; }

    static List<Item> events(Context c) {
        List<Item> l = new ArrayList<>(); if (!calendar(c)) return l;
        long day = LocalDate.now().toEpochDay() + 2440588; // 캘린더가 쓰는 율리우스 날짜
        Uri.Builder u = Instances.CONTENT_BY_DAY_URI.buildUpon(); ContentUris.appendId(u, day); ContentUris.appendId(u, day);
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.KOREA);
        try (Cursor q = c.getContentResolver().query(u.build(), new String[]{Instances._ID, Instances.TITLE, Instances.BEGIN, Instances.ALL_DAY, Instances.START_DAY, Instances.END_DAY}, Instances.VISIBLE + "=1", null, Instances.ALL_DAY + " DESC, " + Instances.BEGIN)) {
            while (q != null && q.moveToNext() && l.size() < 20) {
                if (q.getLong(4) > day || q.getLong(5) < day) continue; String t = q.getString(1); if (t == null || t.trim().isEmpty()) t = "(제목 없음)";
                l.add(new Item(-1 - q.getLong(0), (q.getInt(3) == 1 || q.getLong(4) < day ? "" : f.format(new Date(q.getLong(2))) + " ") + t, true, false));
            }
        } catch (RuntimeException ignored) { }
        return l;
    }
    static List<Item> all(Context c) { List<Item> l = events(c); l.addAll(todos(c)); l.addAll(Ms.items(c)); return l; }
}
