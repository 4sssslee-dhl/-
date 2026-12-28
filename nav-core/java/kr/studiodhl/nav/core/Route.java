package kr.studiodhl.nav.core;
import java.util.*;

public final class Route {
    public static final class Guide { public final int turn; public final String at; public final double cum; Guide(int t, String a, double c) { turn = t; at = a; cum = c; } }
    public final List<double[]> pts = new ArrayList<>();   // {위도, 경도, 출발부터의 거리 m}
    public final List<Guide> guides = new ArrayList<>();
    public double seconds;
    public double length() { return pts.isEmpty() ? 0 : pts.get(pts.size() - 1)[2]; }

    public static double dist(double a, double b, double c, double d) {
        double x = Math.toRadians(d - b) * Math.cos(Math.toRadians((a + c) / 2)), y = Math.toRadians(c - a); return Math.hypot(x, y) * 6371000;
    }
    private void add(double lat, double lon) {
        double[] p = pts.isEmpty() ? null : pts.get(pts.size() - 1); double d = p == null ? 0 : dist(p[0], p[1], lat, lon);
        if (p == null || d > 0.05) pts.add(new double[]{lat, lon, p == null ? 0 : p[2] + d});
    }
    static Route parse(String json) {
        Route r = new Route(); if (json.trim().isEmpty()) return r;
        for (Object f : Json.list(Json.map(Json.parse(json)).get("features"))) {
            Map<String, Object> g = Json.map(Json.map(f).get("geometry")), p = Json.map(Json.map(f).get("properties"));
            List<Object> c = Json.list(g.get("coordinates"));
            if ("LineString".equals(g.get("type"))) for (Object q : c) { List<Object> v = Json.list(q); if (v.size() > 1) r.add(Json.num(v.get(1), 0), Json.num(v.get(0), 0)); }
            else if ("Point".equals(g.get("type")) && c.size() > 1) {
                r.add(Json.num(c.get(1), 0), Json.num(c.get(0), 0));
                if (p.get("totalTime") != null) r.seconds = Json.num(p.get("totalTime"), 0);
                String d = Json.str(p.get("description")); int k = d.indexOf("에서 ");
                r.guides.add(new Guide((int) Json.num(p.get("turnType"), 0), k > 0 ? d.substring(0, k).trim() : "", r.length()));
            }
        }
        if (r.seconds == 0) r.seconds = r.length() / 1.1;
        return r;
    }
}
