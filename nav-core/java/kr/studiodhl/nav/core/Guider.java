package kr.studiodhl.nav.core;
/** 현재 위치를 경로 위에 맞추고 다음 안내를 고른다. */
public final class Guider {
    public final Route r; public final String dest; final Mode m;
    private double at = 0, passed = -1; private int off = 0; private boolean done;
    public Guider(Route r, String dest, Mode m) { this.r = r; this.dest = dest; this.m = m; }
    public double at() { return at; }
    /** {경로까지 거리, 진행 거리} */
    private double[] snap(double la, double lo, double from, double to) {
        double best = 1e9, pos = at, kx = Math.cos(Math.toRadians(la)) * 111195, ky = 111195;
        for (int i = 1; i < r.pts.size(); i++) {
            double[] a = r.pts.get(i - 1), b = r.pts.get(i); if (b[2] < from || a[2] > to) continue;
            double ax = (a[1] - lo) * kx, ay = (a[0] - la) * ky, dx = (b[1] - a[1]) * kx, dy = (b[0] - a[0]) * ky, l = dx * dx + dy * dy;
            double t = l == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / l)), d = Math.hypot(ax + t * dx, ay + t * dy);
            if (d < best) { best = d; pos = a[2] + t * (b[2] - a[2]); }
        }
        return new double[]{best, pos};
    }
    /** 경로를 벗어난 상태가 이어지면 state 가 OFF 가 된다. */
    public Hud update(double lat, double lon, double acc) {
        double limit = Math.max(m.off, acc + 20);
        double[] s = snap(lat, lon, at - 30, at + m.ahead);          // 가까운 구간 먼저: 되돌아오는 길에서 건너뛰지 않게
        if (s[0] > limit) { double[] g = snap(lat, lon, 0, 1e9); if (g[0] <= limit) s = g; }
        if (s[0] <= limit) { at = s[1]; off = 0; } else off++;
        Hud h = new Hud(); h.dest = dest; h.mode = m; h.msg = r.note; double left = Math.max(0, r.length() - at);
        h.remain = (int) Math.round(left); h.secs = (int) Math.round(r.seconds * left / Math.max(1, r.length()));
        if (left < m.arrive && off == 0) done = true;
        if (done) { h.state = "DONE"; h.turn = 201; return h; }
        h.state = off >= 5 ? "OFF" : "GO"; h.turn = 201; h.dist = h.remain;
        if (at < passed - m.back) passed = at;                        // 정말로 되돌아간 경우에만 지난 안내를 되살린다
        for (Route.Guide g : r.guides) if (g.cum < at - m.pass) passed = Math.max(passed, g.cum);
        boolean first = true; double c0 = 0;
        for (Route.Guide g : r.guides) {
            if (!Turn.shown(g.turn) || g.cum <= passed) continue;
            if (first) { h.turn = g.turn; h.dist = (int) Math.max(0, Math.round(g.cum - at)); h.at = g.at; c0 = g.cum; first = false; }
            else { if (g.cum - c0 <= m.gap) { h.next = g.turn; h.nextGap = (int) Math.round(g.cum - c0); } break; }
        }
        return h;
    }
}
