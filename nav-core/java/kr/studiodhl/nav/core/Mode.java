package kr.studiodhl.nav.core;
/** 이동 수단별 기준값. 거리 단위는 m. */
public enum Mode {
    WALK("걷기", 35, 150, 15, 12, 60, 4, 25, 120, 400, 220, 12),
    BIKE("자전거", 35, 200, 20, 20, 100, 5, 30, 180, 600, 350, 20),
    CAR("자동차", 45, 500, 40, 40, 250, 8, 60, 300, 1500, 1000, 40);
    public final String label;
    final int off, ahead, arrive, now, gap, pass, back, look;
    /** 약도 반경, 도로를 한 번에 받는 반경, 다시 받는 이동 거리 */
    public final int view, load, reload;
    Mode(String l, int off, int ahead, int arrive, int now, int gap, int pass, int back, int view, int load, int reload, int look) {
        label = l; this.off = off; this.ahead = ahead; this.arrive = arrive; this.now = now; this.gap = gap; this.pass = pass; this.back = back; this.view = view; this.load = load; this.reload = reload; this.look = look;
    }
    public static Mode of(String s) { for (Mode m : values()) if (m.name().equals(s)) return m; return WALK; }
}
