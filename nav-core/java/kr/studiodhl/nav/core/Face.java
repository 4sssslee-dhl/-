package kr.studiodhl.nav.core;
/** 안경 화면. 480x640 기준. 가운데는 비우지 않되 글자 수를 줄여 한눈에 읽게 한다. */
public final class Face {
    public static final int W = 480, H = 640;
    static String cut(Pen p, String s, float z, boolean b, float w) { if (p.width(s, z, b) <= w) return s; while (s.length() > 1 && p.width(s + "…", z, b) > w) s = s.substring(0, s.length() - 1); return s.trim() + "…"; }
    public static void draw(Pen p, Hud h, String link, String map) {
        if (h == null || h.state.equals("WAIT")) {
            icon(p, 0, 240, 200, 1f);
            p.text(link != null ? link : "휴대폰에서 목적지를 고르세요", 240, 390, 28, true, Pen.CENTER, 2);
            String m = link != null ? "휴대폰 '안경 길안내' 앱을 켜 주세요" : h.msg;
            p.text(cut(p, m, 23, false, 440), 240, 430, 23, false, Pen.CENTER, 1); return;
        }
        if (h.state.equals("DONE")) { icon(p, 201, 240, 200, 1f); p.text("도착했습니다", 240, 390, 44, true, Pen.CENTER, 2); p.text(cut(p, h.dest, 28, false, 440), 240, 440, 28, false, Pen.CENTER, 1); return; }
        if (map != null) { withMap(p, h, link, map); return; }
        icon(p, h.turn, 240, 150, 1f);
        p.text(h.turn == 201 && h.dist < 30 ? "곧 도착" : Hud.m(h.dist), 240, 356, 88, true, Pen.CENTER, 2);
        p.text(h.title(), 240, 410, 40, true, Pen.CENTER, 2);
        if (!h.at.isEmpty()) p.text(cut(p, h.at, 26, false, 440), 240, 448, 26, false, Pen.CENTER, 1);
        if (h.next != 0) p.text("이어서 " + Hud.m(h.nextGap) + " 뒤 " + Turn.name(h.next), 240, 492, 26, true, Pen.CENTER, 1);
        String warn = link != null ? link : h.state.equals("OFF") ? "경로를 다시 찾는 중" : h.msg;
        if (!warn.isEmpty()) p.text(cut(p, warn, 26, true, 440), 240, 536, 26, true, Pen.CENTER, 2);
        foot(p, h);
    }
    private static void foot(Pen p, Hud h) {
        p.line(20, 566, 460, 566, 1, 0);
        String r = (h.mode == Mode.CAR ? h.speed + "km/h · " : "") + Hud.m(h.remain) + " · " + Hud.min(h.secs);
        p.text(r, 460, 606, 28, true, Pen.RIGHT, 2);
        float room = 420 - p.width(r, 28, true); if (room > 110) p.text(cut(p, h.dest, 26, false, room), 20, 606, 26, false, Pen.LEFT, 1);
    }
    /** 위에는 화살표와 거리, 아래에는 약도 */
    private static void withMap(Pen p, Hud h, String link, String map) {
        Sketch.draw(p, map, 226);
        icon(p, h.turn, 92, 104, .8f);
        p.text(h.turn == 201 && h.dist < 30 ? "곧 도착" : Hud.m(h.dist), 190, 98, 74, true, Pen.LEFT, 2);
        p.text(cut(p, h.title(), 34, true, 280), 190, 146, 34, true, Pen.LEFT, 2);
        String warn = link != null ? link : h.state.equals("OFF") ? "경로를 다시 찾는 중" : "", sub = !warn.isEmpty() ? warn : h.next != 0 ? "이어서 " + Hud.m(h.nextGap) + " 뒤 " + Turn.name(h.next) : !h.at.isEmpty() ? h.at : h.msg;
        p.text(cut(p, sub, 24, !warn.isEmpty(), 440), 240, 208, 24, !warn.isEmpty(), Pen.CENTER, warn.isEmpty() ? 1 : 2);
        foot(p, h);
    }
    static void icon(Pen p, int t, float x, float y, float k) {
        if (t == 201) { p.line(x - 40 * k, y + 90 * k, x - 40 * k, y - 90 * k, 16 * k, 2); p.line(x - 40 * k, y - 86 * k, x + 60 * k, y - 48 * k, 16 * k, 2); p.line(x + 60 * k, y - 48 * k, x - 40 * k, y - 8 * k, 16 * k, 2); return; }
        if (Turn.stairs(t)) { for (int i = 0; i < 4; i++) { float a = x + (i * 50 - 100) * .8f * k, b = y + (80 - i * 45) * k, w = 40 * k; p.line(a, b, a + w, b, 16 * k, 2); if (i < 3) p.line(a + w, b, a + w, b - 45 * k, 16 * k, 2); } return; }
        if (Turn.cross(t)) { for (int i = 0; i < 5; i++) p.line(x + (i * 40 - 80) * k, y + 62 * k, x + (i * 40 - 80) * k, y + 96 * k, 18 * k, 1); y -= 40 * k; k *= .78f; }
        double a = Math.toRadians(Turn.angle(t)); float len = 92 * k, th = 24 * k;
        if (t == 14 || t == 15) { p.line(x + 45 * k, y + 90 * k, x + 45 * k, y - 60 * k, th, 2); p.line(x + 45 * k, y - 60 * k, x - 45 * k, y - 60 * k, th, 2); p.line(x - 45 * k, y - 60 * k, x - 45 * k, y + 60 * k, th, 2); head(p, x - 45 * k, y + 70 * k, Math.PI, k, th); return; }
        float ox = x, oy = y;
        if (Turn.angle(t) != 0) { ox = x - (float) Math.sin(a) * 40 * k; p.line(ox, y + 90 * k, ox, oy, th, 2); } else { oy = y + 90 * k; len = 170 * k; }
        float ex = ox + (float) Math.sin(a) * len, ey = oy - (float) Math.cos(a) * len; p.line(ox, oy, ex, ey, th, 2); head(p, ex, ey, a, k, th);
    }
    private static void head(Pen p, float x, float y, double a, float k, float th) { for (int s = -1; s <= 1; s += 2) { double b = a + s * Math.toRadians(140); p.line(x, y, x + (float) Math.sin(b) * 62 * k, y - (float) Math.cos(b) * 62 * k, th, 2); } }
}
