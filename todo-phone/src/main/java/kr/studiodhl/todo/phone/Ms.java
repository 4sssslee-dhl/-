package kr.studiodhl.todo.phone;
import android.content.*;
import android.os.SystemClock;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.*;
import kr.studiodhl.todo.core.*;

/** Microsoft To Do 연결 상태와 동기화. 로그인 정보는 이 휴대폰 안에만 둔다. */
final class Ms {
    static volatile String status = "", userCode = ""; static volatile boolean uiOpen; private static volatile int login; private static volatile long lastSync; private static String access = ""; private static long accessUntil;
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("ms", 0); }
    static boolean on(Context c) { return !sp(c).getString("refresh", "").isEmpty(); }
    static void soon() { lastSync = 0; }

    static synchronized List<Item> items(Context c) {
        String today = LocalDate.now().toString(); List<Item> l = Item.load(sp(c).getString("items", "")); l.removeIf(i -> i.done && !i.day.equals(today)); return l;
    }
    private static Map<Long, Boolean> waiting(Context c) { Map<Long, Boolean> m = new LinkedHashMap<>(); for (Item i : Item.load(sp(c).getString("wait", ""))) m.put(i.id, i.done); return m; }
    private static void put(Context c, List<Item> items, Map<Long, Boolean> wait) { List<Item> w = new ArrayList<>(); for (Map.Entry<Long, Boolean> e : wait.entrySet()) w.add(new Item(e.getKey(), "-", false, e.getValue())); sp(c).edit().putString("items", Item.save(items)).putString("wait", Item.save(w)).apply(); }
    /** 이 번호가 To Do 항목이면 체크하고 true */
    static synchronized boolean mark(Context c, long id, boolean done) {
        List<Item> l = items(c); for (Item i : l) if (i.id == id) { if (i.done != done) { i.done = done; i.day = done ? LocalDate.now().toString() : ""; Map<Long, Boolean> w = waiting(c); w.put(id, done); put(c, l, w); Store.version++; soon(); } return true; }
        return false;
    }

    static void connect(Context c, String client, boolean work) {
        final int me = ++login; status = "로그인 코드를 받는 중"; userCode = "";
        new Thread(() -> {
            try {
                MsTodo.Reply r = MsTodo.code(client, work);
                if (r.code != 200) { if (login == me) status = "코드를 받지 못했습니다. 앱 ID와 계정 종류를 확인하세요\n" + first(r.get("error_description")); return; }
                if (login != me) return; userCode = r.get("user_code"); status = "아래 코드를 로그인 화면에 넣어주세요";
                String device = r.get("device_code"); long wait = Math.max(5, (long) Json.num(r.json.get("interval"), 5)), until = SystemClock.elapsedRealtime() + (long) Json.num(r.json.get("expires_in"), 900) * 1000;
                while (login == me && SystemClock.elapsedRealtime() < until) {
                    SystemClock.sleep(wait * 1000); MsTodo.Reply t; try { t = MsTodo.poll(client, work, device); } catch (IOException e) { continue; }
                    if (login != me) return;
                    if (t.code == 200) { synchronized (Ms.class) { sp(c).edit().putString("client", client).putBoolean("work", work).apply(); keep(c, t); } userCode = ""; status = "연결됨"; soon(); Store.version++; return; }
                    String e = t.get("error"); if (e.equals("slow_down")) wait += 5; else if (!e.equals("authorization_pending")) { userCode = ""; status = "로그인하지 못했습니다\n" + first(t.get("error_description")); return; }
                }
                if (login == me) { userCode = ""; status = "시간이 지났습니다. 다시 눌러주세요"; }
            } catch (IOException | RuntimeException e) { if (login == me) { userCode = ""; status = "인터넷 연결을 확인하세요"; } }
        }).start();
    }
    private static String first(String s) { int i = s.indexOf("Trace ID"); s = i > 0 ? s.substring(0, i) : s; return s.length() > 200 ? s.substring(0, 200) : s; }
    private static void keep(Context c, MsTodo.Reply t) { access = t.get("access_token"); accessUntil = SystemClock.elapsedRealtime() + (long) (Json.num(t.json.get("expires_in"), 3600) - 120) * 1000; String r = t.get("refresh_token"); if (!r.isEmpty()) sp(c).edit().putString("refresh", r).apply(); }
    static synchronized void disconnect(Context c) { login++; access = ""; userCode = status = ""; String id = sp(c).getString("client", ""); sp(c).edit().clear().putString("client", id).apply(); Store.version++; }

    /** 안경이 연결됐거나 앱을 보고 있을 때 1분마다, 체크했을 때는 바로. */
    static void tick(Context c, boolean active) {
        if (!active || !on(c) || (lastSync != 0 && SystemClock.elapsedRealtime() - lastSync < 60000)) return; lastSync = SystemClock.elapsedRealtime();
        try { sync(c); status = "연결됨 · " + new SimpleDateFormat("HH:mm", Locale.KOREA).format(new Date()) + " 갱신"; }
        catch (MsTodo.Expired e) { access = ""; if (on(c)) status = e.getMessage(); }
        catch (IOException | RuntimeException e) { status = "To Do 갱신 실패 · 잠시 뒤 다시 시도합니다"; }
    }
    private static void sync(Context c) throws IOException {
        SharedPreferences p = sp(c); String refresh = p.getString("refresh", "");
        if (access.isEmpty() || SystemClock.elapsedRealtime() > accessUntil) { MsTodo.Reply r = MsTodo.refresh(p.getString("client", ""), p.getBoolean("work", false), refresh); synchronized (Ms.class) { if (!on(c)) return; keep(c, r); } }
        Map<Long, Boolean> send; synchronized (Ms.class) { send = waiting(c); }
        for (Map.Entry<Long, Boolean> e : send.entrySet()) {
            String at = p.getString("at" + e.getKey(), ""); int k = at.indexOf('\n'); if (k > 0) MsTodo.mark(access, at.substring(0, k), at.substring(k + 1), e.getValue());
            synchronized (Ms.class) { Map<Long, Boolean> w = waiting(c); if (e.getValue().equals(w.get(e.getKey()))) { w.remove(e.getKey()); put(c, items(c), w); } }
        }
        List<MsTodo.Task> open = MsTodo.open(access);
        synchronized (Ms.class) {
            if (!on(c)) return; List<Item> old = items(c); Map<Long, Boolean> w = waiting(c); List<Item> now = MsTodo.merge(old, open, w, LocalDate.now().toString());
            SharedPreferences.Editor e = p.edit(); Set<String> keep = new HashSet<>(); for (Item i : now) keep.add("at" + i.id); for (String k : p.getAll().keySet()) if (k.startsWith("at") && !keep.contains(k)) e.remove(k);
            for (MsTodo.Task t : open) e.putString("at" + t.key(), t.list + "\n" + t.id); e.apply();
            if (!Item.save(old).equals(Item.save(now))) { put(c, now, w); Store.version++; }
        }
    }
}
