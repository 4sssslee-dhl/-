package kr.studiodhl.radio.core;
import java.util.*;
/** 480x640 화면 그리기 */
public final class Face {
    public static final int W = 480, H = 640, ROWS = 6;
    public static void list(Pen p, String head, List<Item> rows, int at, String note, int live) {
        p.text(fit(p, head, 28, true, 340), 24, 118, 28, true, Pen.LEFT, 2);
        if (rows.size() > ROWS) p.text((at + 1) + "/" + rows.size(), 456, 116, 20, false, Pen.RIGHT, 0);
        p.line(24, 136, 456, 136, 1, 0);
        if (note != null) { String[] n = note.split("\n"); for (int i = 0; i < n.length; i++) p.text(n[i], 240, 300 + i * 38, i == 0 ? 28 : 22, i == 0, Pen.CENTER, i == 0 ? 2 : 1); return; }
        int top = Math.max(0, Math.min(at - 2, rows.size() - ROWS));
        for (int i = top; i < Math.min(rows.size(), top + ROWS); i++) {
            Item r = rows.get(i); float y = 144 + (i - top) * 66; boolean on = i == at;
            if (on) { p.line(24, y + 12, 24, y + 52, 5, 2); }
            boolean one = r.sub.isEmpty();
            p.text(fit(p, (i == live ? "♪ " : "") + r.title, on ? 25 : 23, on, 412), 42, y + (one ? 40 : 29), on ? 25 : 23, on, Pen.LEFT, on ? 2 : 1);
            if (!one) p.text(fit(p, r.sub, 17, false, 412), 42, y + 53, 17, false, Pen.LEFT, on ? 1 : 0);
        }
    }
    public static void player(Pen p, Item now, String show, String state, boolean playing, long pos, long len) {
        p.text(fit(p, show, 22, false, 432), 240, 190, 22, false, Pen.CENTER, 1);
        List<String> t = wrap(p, now.title, 30, 432, 3); float y = 250; for (String s : t) { p.text(s, 240, y, 30, true, Pen.CENTER, 2); y += 40; }
        p.text(state, 240, 410, 26, true, Pen.CENTER, 2);
        if (len > 0) { p.line(40, 446, 440, 446, 3, 3); p.line(40, 446, 40 + 400f * Math.min(pos, len) / len, 446, 5, 2); p.text(clock(pos), 40, 480, 20, false, Pen.LEFT, 1); p.text(clock(len), 440, 480, 20, false, Pen.RIGHT, 1); }
        p.text("탭 " + (playing ? "멈춤" : "재생") + (now.kind == Item.Kind.RADIO ? " · 밀기 다른 방송" : " · 밀기 30초") + " · 두 번 탭 목록", 240, 530, 18, false, Pen.CENTER, 0);
    }
    static String clock(long ms) { long s = Math.max(0, ms / 1000); return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.US, "%d:%02d", s / 60, s % 60); }
    static String fit(Pen p, String s, float z, boolean b, float w) { if (p.width(s, z, b) <= w) return s; int n = s.length(); while (n > 0 && p.width(s.substring(0, n) + "…", z, b) > w) n--; if (n > 0 && Character.isHighSurrogate(s.charAt(n - 1))) n--; return s.substring(0, n).trim() + "…"; }
    static List<String> wrap(Pen p, String s, float z, float w, int max) {
        List<String> out = new ArrayList<>(); String left = s;
        while (!left.isEmpty() && out.size() < max - 1 && p.width(left, z, true) > w) { int n = left.length(); while (n > 1 && p.width(left.substring(0, n), z, true) > w) n--; int sp = left.lastIndexOf(' ', n); if (sp > n / 2) n = sp; out.add(left.substring(0, n).trim()); left = left.substring(n).trim(); }
        if (!left.isEmpty()) out.add(fit(p, left, z, true, w)); return out;
    }
}
