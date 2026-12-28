package kr.studiodhl.nav.core;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.*;

/** 약도. 휴대폰이 진행 방향을 위로 돌려 잘라낸 선을 안경에 보내고, 안경은 그대로 그린다. */
public final class Sketch {
    /** 주변 도로와 역·출구 이름 (오픈스트리트맵) */
    public static final class Area {
        final double lat, lon; final Mode mode; final List<double[][]> ways = new ArrayList<>(); final List<Boolean> major = new ArrayList<>(); final List<Object[]> names = new ArrayList<>();
        Area(double a, double o, Mode m) { lat = a; lon = o; mode = m; }
        public double lat() { return lat; } public double lon() { return lon; }
        public boolean covers(double a, double o, Mode m) { return m == mode && Route.dist(lat, lon, a, o) < m.reload; }
    }
    public static Area load(double lat, double lon, Mode m) throws IOException {
        String kind = m == Mode.CAR ? "(motorway|trunk|primary|secondary|tertiary)(_link)?|unclassified" : "(trunk|primary|secondary|tertiary)(_link)?|unclassified|residential|living_street|pedestrian|path|cycleway" + (m == Mode.WALK ? "|footway|steps" : "");
        String at = String.format(Locale.US, "(around:%d,%.5f,%.5f)", m.load, lat, lon);
        String q = "[out:json][timeout:20];(way" + at + "[highway~\"^(" + kind + ")$\"][footway!~\"sidewalk|crossing\"];node" + at + "[railway~\"^(station|subway_entrance)$\"];nwr" + at + "[amenity=cinema][name];);out geom qt;";
        return parse(Net.call("https://overpass-api.de/api/interpreter", "data=" + URLEncoder.encode(q, "UTF-8"), "application/x-www-form-urlencoded", null), lat, lon, m);
    }
    static Area parse(String json, double lat, double lon, Mode m) {
        Area a = new Area(lat, lon, m);
        for (Object o : Json.list(Json.map(Json.parse(json)).get("elements"))) {
            Map<String, Object> e = Json.map(o), t = Json.map(e.get("tags")); String hw = Json.str(t.get("highway"));
            List<Object> g = Json.list(e.get("geometry"));
            if (!hw.isEmpty() && g.size() > 1) {
                double[][] w = new double[g.size()][]; for (int i = 0; i < w.length; i++) { Map<String, Object> p = Json.map(g.get(i)); w[i] = new double[]{Json.num(p.get("lat"), 0), Json.num(p.get("lon"), 0)}; }
                a.ways.add(w); a.major.add(hw.matches("(motorway|trunk|primary|secondary).*")); continue;
            }
            double la = Json.num(e.get("lat"), 0), lo = Json.num(e.get("lon"), 0); Map<String, Object> b = Json.map(e.get("bounds"));
            if (la == 0 && !b.isEmpty()) { la = (Json.num(b.get("minlat"), 0) + Json.num(b.get("maxlat"), 0)) / 2; lo = (Json.num(b.get("minlon"), 0) + Json.num(b.get("maxlon"), 0)) / 2; }
            String rail = Json.str(t.get("railway")), n = Json.str(t.get("name:ko")); if (n.isEmpty()) n = Json.str(t.get("name"));
            if (rail.equals("subway_entrance")) { String r = Json.str(t.get("ref")); if (m == Mode.CAR || !r.matches("[\\d-]+")) continue; n = r + "번 출구"; }
            else if (rail.equals("station") && !n.isEmpty() && !n.endsWith("역")) n += "역";
            if (la != 0 && !n.isEmpty()) a.names.add(new Object[]{la, lo, n});
        }
        return a;
    }

    // 화면: 폭 480, 높이 330, 내 위치는 위에서 230. 1R = 220px
    static final double SX = 240 / 220.0, UP = 1.0, DOWN = 100 / 220.0; static final int MAX = 700;
    private final double la0, lo0, kx, sin, cos; private final Mode m; private final StringBuilder out = new StringBuilder(); private int n;
    private Sketch(double la, double lo, double head, Mode m) { la0 = la; lo0 = lo; this.m = m; kx = Math.cos(Math.toRadians(la)) * 111195; sin = Math.sin(Math.toRadians(head)); cos = Math.cos(Math.toRadians(head)); }
    private double[] at(double la, double lo) { double x = (lo - lo0) * kx, y = (la - la0) * 111195; return new double[]{(x * cos - y * sin) / m.view, (x * sin + y * cos) / m.view}; }
    /** 화면 밖을 잘라낸 선분 하나를 1/100R 단위로 적는다. */
    private void seg(double[] a, double[] b, char kind) {
        double t0 = 0, t1 = 1, dx = b[0] - a[0], dy = b[1] - a[1]; double[] p = {-dx, dx, -dy, dy}, q = {a[0] + SX, SX - a[0], a[1] + DOWN, UP - a[1]};
        for (int i = 0; i < 4; i++) { if (p[i] == 0) { if (q[i] < 0) return; continue; } double r = q[i] / p[i]; if (p[i] < 0) t0 = Math.max(t0, r); else t1 = Math.min(t1, r); }
        if (t0 >= t1) return;
        long x1 = Math.round((a[0] + t0 * dx) * 100), y1 = Math.round((a[1] + t0 * dy) * 100), x2 = Math.round((a[0] + t1 * dx) * 100), y2 = Math.round((a[1] + t1 * dy) * 100);
        if (x1 == x2 && y1 == y2) return;
        out.append(kind).append(x1).append(',').append(y1).append(',').append(x2).append(',').append(y2).append(' '); n++;
    }
    /** area·guide 는 없어도 된다. head: 경로가 없을 때 쓸 진행 방향(도) */
    public static String line(Area area, Guider g, boolean onRoute, double lat, double lon, double head, Mode m) {
        double at = g == null ? 0 : g.at();
        if (g != null && onRoute) {
            double[] p = g.r.point(at), q = g.r.point(Math.min(g.r.length(), at + m.look)); lat = p[0]; lon = p[1];
            if (Route.dist(p[0], p[1], q[0], q[1]) > 2) head = Math.toDegrees(Math.atan2((q[1] - p[1]) * Math.cos(Math.toRadians(p[0])), q[0] - p[0]));
        }
        Sketch s = new Sketch(lat, lon, head, m);
        if (g != null) {
            double[] last = onRoute ? new double[]{0, 0} : null;
            for (double[] p : g.r.pts) { if (onRoute && p[2] <= at) continue; if (p[2] > at + m.view * 6) break; double[] c = s.at(p[0], p[1]); if (last != null) s.seg(last, c, 'r'); last = c; }
        }
        StringBuilder names = new StringBuilder();
        if (area != null) {
            for (int i = 0; i < area.ways.size() && s.n < MAX; i++) { double[] last = null; for (double[] p : area.ways.get(i)) { double[] c = s.at(p[0], p[1]); if (last != null) s.seg(last, c, area.major.get(i) ? 'm' : 's'); last = c; } }
            List<Object[]> near = new ArrayList<>();
            for (Object[] o : area.names) { double[] c = s.at((Double) o[0], (Double) o[1]); if (Math.abs(c[0]) < .8 && c[1] > -.3 && c[1] < .9) near.add(new Object[]{Math.hypot(c[0], c[1]), c, o[2]}); }
            near.sort((a, b) -> Double.compare((Double) a[0], (Double) b[0]));
            for (int i = 0; i < Math.min(4, near.size()); i++) { double[] c = (double[]) near.get(i)[1]; names.append(Math.round(c[0] * 100)).append(',').append(Math.round(c[1] * 100)).append(',').append(near.get(i)[2].toString().replaceAll("[;,\\t\\r\\n]", " ")).append(';'); }
        }
        return "M1\t" + s.out.toString().trim() + "\t" + names + "\n";
    }

    /** 안경 쪽: 받은 줄을 y0 아래 330px 안에 그린다. */
    static void draw(Pen p, String line, float y0) {
        String[] f = line.split("\t", -1); if (f.length != 3) return; float cx = 240, cy = y0 + 230, k = 2.2f; List<float[]> way = new ArrayList<>();
        for (char kind : new char[]{'s', 'm', 'r'}) for (String w : f[1].split(" ")) {
            if (w.isEmpty() || w.charAt(0) != kind) continue; String[] v = w.substring(1).split(",");
            try { float x1 = cx + k * Integer.parseInt(v[0]), y1 = cy - k * Integer.parseInt(v[1]), x2 = cx + k * Integer.parseInt(v[2]), y2 = cy - k * Integer.parseInt(v[3]);
                if (kind == 'r') for (int i = 0; i <= 24; i++) way.add(new float[]{x1 + (x2 - x1) * i / 24, y1 + (y2 - y1) * i / 24});
                p.line(x1, y1, x2, y2, kind == 'r' ? 9 : kind == 'm' ? 5 : 2.5f, kind == 'r' ? 2 : 3); } catch (RuntimeException ignored) { }
        }
        p.line(cx, cy - 20, cx - 13, cy + 13, 7, 2); p.line(cx, cy - 20, cx + 13, cy + 13, 7, 2); p.line(cx - 13, cy + 13, cx, cy + 5, 7, 2); p.line(cx + 13, cy + 13, cx, cy + 5, 7, 2);
        List<float[]> used = new ArrayList<>(); used.add(new float[]{cx - 30, cy - 30, cx + 30, cy + 24});
        for (String w : f[2].split(";")) {
            String[] v = w.split(",", 3); if (v.length != 3) continue;
            try {
                float x = cx + k * Integer.parseInt(v[0]), y = cy - k * Integer.parseInt(v[1]), half = p.width(v[2], 21, true) / 2 + 5; y = Math.max(y0 + 22, y); final float x0 = x;
                // 갈 길과 다른 이름을 가리지 않는 자리를 찾는다. 없으면 적지 않는다
                for (float dx : new float[]{0, -half * .6f, half * .6f, -half - 10, half + 10}) {
                    x = Math.max(half, Math.min(480 - half, x0 + dx)); float[] b = {x - half, y - 20, x + half, y + 7}; boolean hit = false;
                    for (float[] u : used) hit |= b[0] < u[2] && b[2] > u[0] && b[1] < u[3] && b[3] > u[1];
                    for (float[] q : way) hit |= q[0] > b[0] - 6 && q[0] < b[2] + 6 && q[1] > b[1] - 6 && q[1] < b[3] + 6;
                    if (hit) continue; used.add(b); p.clear(b[0], b[1], b[2] - b[0], b[3] - b[1]); p.text(v[2], x, y, 21, true, Pen.CENTER, 1); break;
                }
            } catch (RuntimeException ignored) { }
        }
    }
}
