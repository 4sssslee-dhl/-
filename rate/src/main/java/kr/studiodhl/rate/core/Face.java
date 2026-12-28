package kr.studiodhl.rate.core;
import java.text.SimpleDateFormat;
import java.util.*;
public final class Face {
    public static final int W = 480, H = 640;
    static String n(double v) { return String.format(Locale.US, "%,.1f", v); }
    static String t(long at, String f) { SimpleDateFormat s = new SimpleDateFormat(f, Locale.KOREA); s.setTimeZone(TimeZone.getTimeZone("Asia/Seoul")); return s.format(new Date(at)); }
    /** 작게 보기 세 단계. 밀어서 바꾼다. */
    public static final float[] SIZES = {.8f, 1f, 1.3f};
    public static void draw(Pen p, Rates r, long now, int size, boolean chart) {
        if (chart || r.at == 0) { draw(new Zoom(p, .7f, 72, 96), r, now); return; }
        float k = SIZES[size]; Zoom z = new Zoom(p, k, 240 - 240 * k, 320 - 320 * k); boolean fresh = now - r.at < 60000;
        for (int i = 0; i < 2; i++) {
            double v = i == 0 ? r.usd : r.eur; float y = 310 + i * 48; List<double[]> h = r.past;
            z.text(i == 0 ? "달러" : "유로", 100, y, 24, false, Pen.LEFT, 1); z.text(n(v), 292, y, 36, true, Pen.RIGHT, 2);
            if (!h.isEmpty()) { double d = Math.round((v - h.get(h.size() - 1)[i]) * 10) / 10.0; z.text(d == 0 ? "-" : (d > 0 ? "▲" : "▼") + n(Math.abs(d)), 380, y, 22, true, Pen.RIGHT, 1); }
        }
        z.text(fresh ? t(r.at, "HH:mm") : "연결 끊김 · " + t(r.at, "HH:mm") + " 값", 240, 392, 18, !fresh, Pen.CENTER, fresh ? 0 : 2);
    }
    static void draw(Pen p, Rates r, long now) {
        if (r.at == 0) { p.text("환율", 240, 280, 40, true, Pen.CENTER, 2); p.text("가져오는 중 · 와이파이 필요", 240, 330, 25, false, Pen.CENTER, 1); return; }
        boolean fresh = now - r.at < 60000;
        p.text("환율", 20, 48, 32, true, Pen.LEFT, 2);
        p.text(fresh ? "실시간 " + t(r.at, "HH:mm:ss") : "연결 끊김 · " + t(r.at, t(r.at, "yyyyMMdd").equals(t(now, "yyyyMMdd")) ? "HH:mm" : "M/d HH:mm") + " 값", 460, 46, 24, !fresh, Pen.RIGHT, fresh ? 1 : 2);
        one(p, r, 0, "1달러", r.usd, 76); p.line(20, 340, 460, 340, 1, 0); one(p, r, 1, "1유로", r.eur, 348);
        if (!r.days.isEmpty()) p.text("▲▼ " + r.days.get(r.days.size() - 1).substring(5).replace('-', '.') + " 유럽중앙은행 고시 대비", 240, 626, 19, false, Pen.CENTER, 0);
    }
    private static void one(Pen p, Rates r, int k, String name, double v, float y) {
        p.text(name, 20, y + 34, 28, true, Pen.LEFT, 1);
        List<double[]> h = r.past;
        if (!h.isEmpty()) { double b = h.get(h.size() - 1)[k], d = Math.round((v - b) * 10) / 10.0; p.text(d == 0 ? "변동 없음" : (d > 0 ? "▲" : "▼") + n(Math.abs(d)) + " (" + String.format(Locale.US, "%.2f", Math.abs(v - b) / b * 100) + "%)", 460, y + 34, 26, true, Pen.RIGHT, 2); }
        p.text(n(v) + "원", 240, y + 116, 80, true, Pen.CENTER, 2);
        if (h.size() < 2) return;
        double lo = v, hi = v; for (double[] q : h) { lo = Math.min(lo, q[k]); hi = Math.max(hi, q[k]); }
        double g = Math.max(.1, hi - lo); float x0 = 24, w = 340, top = y + 148, ht = 90, px = 0, py = 0;
        for (int i = 0; i <= h.size(); i++) { double q = i < h.size() ? h.get(i)[k] : v; float x = x0 + w * i / h.size(), yy = (float) (top + ht * (hi - q) / g); if (i > 0) p.line(px, py, x, yy, 3.5f, i == h.size() ? 2 : 1); px = x; py = yy; }
        p.line(px, py, px, py, 13, 2);
        p.text("한 달 최고", 460, top + 8, 18, false, Pen.RIGHT, 0); p.text(n(hi), 460, top + 32, 23, false, Pen.RIGHT, 1); p.text("최저", 460, top + 66, 18, false, Pen.RIGHT, 0); p.text(n(lo), 460, top + 90, 23, false, Pen.RIGHT, 1);
    }
}
