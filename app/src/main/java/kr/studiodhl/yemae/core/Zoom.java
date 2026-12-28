package kr.studiodhl.yemae.core;
/** 다른 그리기 도구를 (x, y) 기준으로 k배 줄여 쓴다. */
final class Zoom implements Pen {
    private final Pen p; private final float k, x, y;
    Zoom(Pen p, float k, float x, float y) { this.p = p; this.k = k; this.x = x; this.y = y; }
    public float width(String s, float z, boolean b) { return p.width(s, z * k, b) / k; }
    public void text(String s, float a, float b, float z, boolean bold, int al, int l) { p.text(s, x + a * k, y + b * k, z * k, bold, al, l); }
    public void box(float a, float b, float w, float h, boolean f, int l) { p.box(x + a * k, y + b * k, w * k, h * k, f, l); }
    public void line(float a, float b, float c, float d, float t, int l) { p.line(x + a * k, y + b * k, x + c * k, y + d * k, t * k, l); }
}
