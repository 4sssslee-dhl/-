package kr.studiodhl.nav.core;
import java.util.*;

public final class Route {
    public static final class Guide { public final int turn; public final String at; public final double cum; Guide(int t, String a, double c) { turn = t; at = a; cum = c; } }
    public final List<double[]> pts = new ArrayList<>();   // {위도, 경도, 출발부터의 거리 m}
    public final List<Guide> guides = new ArrayList<>();
    public double seconds; public String note = "";
    public double length() { return pts.isEmpty() ? 0 : pts.get(pts.size() - 1)[2]; }

    public static double dist(double a, double b, double c, double d) {
        double x = Math.toRadians(d - b) * Math.cos(Math.toRadians((a + c) / 2)), y = Math.toRadians(c - a); return Math.hypot(x, y) * 6371000;
    }
    void add(double lat, double lon) {
        double[] p = pts.isEmpty() ? null : pts.get(pts.size() - 1); double d = p == null ? 0 : dist(p[0], p[1], lat, lon);
        if (p == null || d > 0.05) pts.add(new double[]{lat, lon, p == null ? 0 : p[2] + d});
    }
    private static String road(Map<String, Object> p) { String n = Json.str(p.get("nextRoadName")); return n.isEmpty() ? "" : n + " 방면"; }
    /** 출발부터 d(m) 지점의 {위도, 경도} */
    public double[] point(double d) {
        for (int i = 1; i < pts.size(); i++) { double[] a = pts.get(i - 1), b = pts.get(i); if (b[2] >= d) { double t = Math.max(0, (d - a[2]) / (b[2] - a[2])); return new double[]{a[0] + t * (b[0] - a[0]), a[1] + t * (b[1] - a[1])}; } }
        return pts.get(pts.size() - 1);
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
                r.guides.add(new Guide((int) Json.num(p.get("turnType"), 0), k > 0 ? d.substring(0, k).trim() + "에서" : road(p), r.length()));
            }
        }
        if (r.seconds == 0) r.seconds = r.length() / 1.1;
        return r;
    }
}
