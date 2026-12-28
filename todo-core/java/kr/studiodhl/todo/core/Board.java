package kr.studiodhl.todo.core;
import java.util.*;
/** 안경 화면. 480x640 기준. 아래 칸에는 고른 할 일을 끝까지 보여준다. */
public final class Board {
    public static final int W = 480, H = 640, PER = 6;
    private List<Item> items = new ArrayList<>(); private long sel = -1;
    /** 휴대폰이 아직 받지 못한 체크. 연결되면 다시 보낸다. */
    public final Map<Long, Boolean> pending = new LinkedHashMap<>();
    public List<Item> items() { return items; }
    /** 일정 → 남은 할 일 → 완료 순 */
    public void set(List<Item> l) {
        int old = cursor(); boolean had = !items.isEmpty();
        for (Item i : l) { Boolean d = pending.get(i.id); if (d != null) i.done = d; }
        List<Item> s = new ArrayList<>(l); s.sort(Comparator.comparingInt(i -> i.event ? 0 : i.done ? 2 : 1)); items = s;
        int now = find(sel); if (now > old && s.get(now).done) sel = s.get(old).id;   // 완료한 일이 뒤로 가면 다음 할 일을 고른다
        if (find(sel) < 0) sel = s.isEmpty() ? -1 : had ? s.get(Math.min(old, s.size() - 1)).id : first();
    }
    private long first() { for (Item i : items) if (!i.event && !i.done) return i.id; return items.get(0).id; }
    private int find(long id) { for (int i = 0; i < items.size(); i++) if (items.get(i).id == id) return i; return -1; }
    private int cursor() { return Math.max(0, find(sel)); }
    public void move(int d) { if (!items.isEmpty()) sel = items.get(Math.max(0, Math.min(items.size() - 1, cursor() + d))).id; }
    /** 고른 할 일을 완료/취소. 바뀐 항목을 돌려준다. 자리는 다음 목록을 받을 때 정리된다. */
    public Item tap() { if (items.isEmpty()) return null; Item i = items.get(cursor()); if (i.event) return null; i.done = !i.done; pending.put(i.id, i.done); return i; }

    static String cut(Pen p, String s, float z, boolean b, float w) { if (p.width(s, z, b) <= w) return s; while (s.length() > 1 && p.width(s + "…", z, b) > w) s = s.substring(0, s.length() - 1); return s.trim() + "…"; }
    public void draw(Pen p, String date, boolean linked) {
        int left = 0; for (Item i : items) if (!i.event && !i.done) left++;
        p.text(items.isEmpty() ? "할 일" : left == 0 ? "할 일 끝" : "할 일 " + left + "개", 20, 50, 34, true, Pen.LEFT, 2);
        p.text(date, W - 20, 48, 23, false, Pen.RIGHT, 1);
        if (items.isEmpty()) {
            p.text(linked ? "적어둔 할 일이 없습니다" : "휴대폰 연결 중", 240, 300, 30, true, Pen.CENTER, 2);
            p.text(linked ? "휴대폰 '안경 할 일'에서 적어주세요" : "휴대폰 '안경 할 일' 앱을 켜 주세요", 240, 344, 23, false, Pen.CENTER, 1); return;
        }
        int c = cursor(), page = c / PER;
        for (int k = 0; k < PER; k++) {
            int i = page * PER + k; if (i >= items.size()) break; Item t = items.get(i); float y = 76 + k * 66; boolean on = i == c; int lv = t.done ? 0 : on ? 2 : 1;
            if (on) { p.line(12, y, 468, y, 3, 2); p.line(12, y + 60, 468, y + 60, 3, 2); p.line(12, y, 12, y + 60, 3, 2); p.line(468, y, 468, y + 60, 3, 2); }
            float x = 30, b = y + 17, s = 26;
            if (t.event) { p.line(x + 13, b, x + 13, b + s, 6, lv); }
            else { p.line(x, b, x + s, b, 3, lv); p.line(x + s, b, x + s, b + s, 3, lv); p.line(x + s, b + s, x, b + s, 3, lv); p.line(x, b + s, x, b, 3, lv); if (t.done) { p.line(x + 5, b + 13, x + 11, b + 20, 5, 2); p.line(x + 11, b + 20, x + 23, b + 3, 5, 2); } }
            String s1 = cut(p, t.text, 28, on, 374); p.text(s1, 74, y + 40, 28, on, Pen.LEFT, lv);
            if (t.done) p.line(74, y + 31, 74 + p.width(s1, 28, on), y + 31, 2, 0);
        }
        p.line(20, 486, 460, 486, 1, 0);
        String t = items.get(c).text; int n = 0;
        while (!t.isEmpty() && n < 3) { int e = t.length(); while (e > 1 && p.width(t.substring(0, e), 25, false) > 440) e--; if (e < t.length()) { int sp = t.lastIndexOf(' ', e); if (sp > 6) e = sp; } p.text(n == 2 ? cut(p, t, 25, false, 440) : t.substring(0, e).trim(), 20, 518 + n * 32, 25, false, Pen.LEFT, 1); t = t.substring(e).trim(); n++; }
        int pages = (items.size() + PER - 1) / PER;
        p.text((pages > 1 ? (page + 1) + "/" + pages + "쪽 · " : "") + (!linked ? "휴대폰 연결 안 됨 · 저장된 목록" : items.get(c).event ? "오늘 일정" : items.get(c).done ? "탭 = 완료 취소" : "탭 = 완료"), 240, 624, 21, false, Pen.CENTER, 0);
    }
}
