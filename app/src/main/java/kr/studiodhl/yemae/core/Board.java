package kr.studiodhl.yemae.core;
import java.text.SimpleDateFormat;
import java.util.*;

/** 화면 상태와 그림. 가로 480 기준으로 그리고 안경 화면에 맞춰 늘린다. */
public final class Board {
    public static final int W = 480, H = 640, PER = 5, SHOW = 20;
    public List<Snap> snaps = new ArrayList<>();
    public String mine = Row.norm("듄: 파트 3");
    public String status = "";
    public boolean loading;
    int cursor = 0;          // -1 = 새로고침 줄
    String detail = null;

    public Snap now() { return snaps.isEmpty() ? null : snaps.get(snaps.size() - 1); }
    int count() { return now() == null ? 0 : Math.min(SHOW, now().rows.size()); }

    public enum Act { NONE, REFRESH, MINE }
    public void move(int d) {
        int n = count();
        if (detail != null) { int i = index(detail); if (n > 0) { i = Math.max(0, Math.min(n - 1, i + d)); detail = now().rows.get(i).key(); cursor = i; } }
        else cursor = Math.max(-1, Math.min(n - 1, cursor + d));
    }
    public Act tap() {
        if (detail != null) { mine = mine.equals(detail) ? "" : detail; return Act.MINE; }
        if (cursor < 0 || count() == 0) return Act.REFRESH;
        detail = now().rows.get(cursor).key(); return Act.NONE;
    }
    /** 뒤로. 목록이면 false(앱 종료). */
    public boolean back() { if (detail == null) return false; detail = null; return true; }
    int index(String k) { for (int i = 0; i < count(); i++) if (now().rows.get(i).key().equals(k)) return i; return 0; }

    static String t(long at, String f) { SimpleDateFormat s = new SimpleDateFormat(f, Locale.KOREA); s.setTimeZone(Slots.KST); return s.format(new Date(at)); }
    static String n(long v) { return String.format(Locale.US, "%,d", v); }
    static String cut(Pen p, String s, float size, boolean b, float w) {
        if (p.width(s, size, b) <= w) return s;
        while (s.length() > 1 && p.width(s + "…", size, b) > w) s = s.substring(0, s.length() - 1);
        return s.trim() + "…";
    }
    static double diff(Row r, Row q) { return Math.round((r.rate - q.rate) * 10) / 10.0; }
    static String delta(double d) { return d == 0 ? "변동 없음" : (d > 0 ? "▲" : "▼") + String.format(Locale.US, "%.1f", Math.abs(d)) + "%p"; }

    public void draw(Pen p) {
        Snap s = now();
        if (s == null) {
            p.text("실시간 예매율", W / 2f, 270, 36, true, Pen.CENTER, 2);
            p.text(loading ? "KOBIS에서 가져오는 중" : status.isEmpty() ? "탭하면 가져옵니다" : status, W / 2f, 320, 24, false, Pen.CENTER, 1);
            if (!loading && !status.isEmpty()) p.text("탭하면 다시 시도", W / 2f, 356, 24, false, Pen.CENTER, 1);
            return;
        }
        Snap prev = Snap.before(snaps, s);
        if (detail != null && s.find(detail) == null) detail = null;
        if (detail != null) detail(p, s, prev); else list(p, s, prev);
    }

    void list(Pen p, Snap s, Snap prev) {
        cursor = Math.min(cursor, count() - 1);
        p.text(t(s.at, "HH:mm") + " 예매율", 20, 50, 32, true, Pen.LEFT, 2);
        p.text(loading ? "가져오는 중" : !status.isEmpty() ? status : cursor < 0 ? "탭 = 새로고침" : t(s.at, "M월 d일"), W - 20, 48, 22, cursor < 0, Pen.RIGHT, cursor < 0 ? 2 : 1);
        if (cursor < 0) p.box(8, 12, W - 16, 54, false, 2);
        List<String> al = Snap.alerts(s, prev, mine);
        if (!al.isEmpty()) {
            p.box(8, 76, W - 16, 42, true, 2);
            p.text(cut(p, (al.size() > 1 ? "급변 " + al.size() + "편  " : "급변  ") + al.get(0), 22, true, W - 40), 20, 105, 22, true, Pen.LEFT, -1);
        } else p.text(prev == null ? "다음 수집부터 증감이 나옵니다" : t(prev.at, "HH:mm") + " 대비 급변 없음", 20, 105, 22, false, Pen.LEFT, 0);
        int page = Math.max(0, cursor) / PER;
        for (int i = 0; i < PER; i++) {
            int k = page * PER + i; if (k >= count()) break;
            Row r = s.rows.get(k); Row q = prev == null ? null : prev.find(r.key()); float y = 128 + i * 92;
            boolean on = k == cursor, my = r.key().equals(mine);
            if (on) p.box(8, y, W - 16, 86, false, 2);
            p.text(String.valueOf(r.rank), 42, y + 40, 30, true, Pen.CENTER, on ? 2 : 1);
            String rate = r.rate + "%"; float rw = p.width(rate, 34, true);
            p.text(rate, W - 20, y + 40, 34, true, Pen.RIGHT, 2);
            p.text(cut(p, (my ? "★ " : "") + r.title, 27, true, W - 20 - rw - 14 - 72), 72, y + 38, 27, true, Pen.LEFT, on || my ? 2 : 1);
            p.text(n(r.count) + "명", 72, y + 72, 23, false, Pen.LEFT, 1);
            if (prev != null) { double d = q == null ? 0 : diff(r, q); p.text(q != null ? delta(d) : prev.rows.size() < SHOW ? "" : "새 진입", W - 20, y + 72, 23, Math.abs(d) >= Snap.SHARP, Pen.RIGHT, d == 0 ? 0 : 2); }
        }
        p.text((page + 1) + "/" + ((count() + PER - 1) / PER) + "쪽 · 밀기 이동 · 탭 자세히", W / 2f, 622, 20, false, Pen.CENTER, 0);
    }

    void detail(Pen p, Snap s, Snap prev) {
        Row r = s.find(detail), q = prev == null ? null : prev.find(detail);
        boolean my = detail.equals(mine);
        p.text(r.rank + "위", 20, 54, 34, true, Pen.LEFT, 2);
        p.text(t(s.at, "M월 d일 HH:mm"), W - 20, 50, 22, false, Pen.RIGHT, 1);
        // 제목은 두 줄까지
        String title = (my ? "★ " : "") + r.title; int c = title.length();
        while (c > 1 && p.width(title.substring(0, c), 30, true) > W - 40) c--;
        if (c < title.length()) { int sp = title.lastIndexOf(' ', c); if (sp > 3) c = sp; }
        p.text(title.substring(0, c).trim(), 20, 104, 30, true, Pen.LEFT, 2);
        if (c < title.length()) p.text(cut(p, title.substring(c).trim(), 30, true, W - 40), 20, 142, 30, true, Pen.LEFT, 2);
        p.text(r.rate + "%", 20, 232, 78, true, Pen.LEFT, 2);
        if (q != null) p.text(delta(diff(r, q)), W - 20, 230, 34, true, Pen.RIGHT, 2);
        p.text("예매 " + n(r.count) + "명", 20, 284, 28, true, Pen.LEFT, 1);
        if (q != null) { long d = r.count - q.count; p.text((d >= 0 ? "+" : "-") + n(Math.abs(d)) + "명", W - 20, 284, 28, false, Pen.RIGHT, 1); }
        p.text((r.open.isEmpty() ? "" : "개봉 " + r.open.replace('-', '.')) , 20, 322, 22, false, Pen.LEFT, 0);
        if (q != null) p.text(t(prev.at, "HH:mm") + " 대비", W - 20, 322, 22, false, Pen.RIGHT, 0);
        chart(p, 360, 190);
        p.text((my ? "탭 = 내 영화 해제" : "탭 = 내 영화로") + " · 두 번 탭 = 목록", W / 2f, 622, 20, false, Pen.CENTER, 0);
    }
    /** 최근 12회 예매율. 세로는 최소~최대에 맞춘다. */
    void chart(Pen p, float top, float h) {
        List<Snap> v = new ArrayList<>(); for (Snap x : snaps) if (x.find(detail) != null) v.add(x);
        if (v.size() > 12) v = v.subList(v.size() - 12, v.size());
        if (v.size() < 2) { p.text("기록이 쌓이면 추이가 나옵니다", W / 2f, top + h / 2, 22, false, Pen.CENTER, 0); return; }
        double lo = 1e9, hi = -1e9; for (Snap x : v) { double a = x.find(detail).rate; lo = Math.min(lo, a); hi = Math.max(hi, a); }
        double pad = Math.max(0.3, (hi - lo) * .15); float y0 = top + 26, yh = h - 30; float px = 0, py = 0;
        p.line(20, top + h, W - 20, top + h, 1, 0);
        for (int i = 0; i < v.size(); i++) {
            double a = v.get(i).find(detail).rate; float x = 44 + i * (W - 88f) / (v.size() - 1), y = (float) (y0 + yh * (hi + pad - a) / (hi - lo + 2 * pad));
            if (i > 0) p.line(px, py, x, y, 4, 2);
            p.box(x - 4, y - 4, 8, 8, true, 2);
            if (i == 0 || i == v.size() - 1) { p.text(a + "%", x, y - 14, 20, false, Pen.CENTER, 1); p.text(t(v.get(i).at, "HH:mm"), x, top + h + 24, 20, false, Pen.CENTER, 0); }
            px = x; py = y;
        }
    }
}
