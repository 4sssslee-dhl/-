package kr.studiodhl.nav.core;
/** 휴대폰이 안경에 1초마다 보내는 한 줄. */
public final class Hud {
    public static final java.util.UUID ID = java.util.UUID.fromString("6d1f2c3a-8f0b-4a57-9d0e-2f6c1a7be4d1");
    public String state = "WAIT", dest = "", at = "", msg = ""; // WAIT, GO, OFF(경로 이탈), DONE
    public int turn, dist, next, nextGap, remain, secs, speed; public Mode mode = Mode.WALK;
    public String line() { return String.join("\t", "H2", state, "" + turn, "" + dist, "" + next, "" + nextGap, "" + remain, "" + secs, c(dest), c(at), c(msg), mode.name(), "" + speed) + "\n"; }
    private static String c(String s) { return s.replaceAll("[\\t\\r\\n]", " "); }
    public static Hud read(String l) {
        String[] f = l.split("\t", -1); if (f.length != 13 || !f[0].equals("H2")) return null;
        try { Hud h = new Hud(); h.state = f[1]; h.turn = Integer.parseInt(f[2]); h.dist = Integer.parseInt(f[3]); h.next = Integer.parseInt(f[4]); h.nextGap = Integer.parseInt(f[5]); h.remain = Integer.parseInt(f[6]); h.secs = Integer.parseInt(f[7]); h.dest = f[8]; h.at = f[9]; h.msg = f[10]; h.mode = Mode.of(f[11]); h.speed = Integer.parseInt(f[12]); return h; }
        catch (NumberFormatException e) { return null; }
    }
    public static String m(int d) { return d >= 1000 ? String.format(java.util.Locale.US, "%.1fkm", d / 1000.0) : (d >= 30 ? d / 10 * 10 : d) + "m"; }
    public static String min(int secs) { int m = Math.max(1, Math.round(secs / 60f)); return m < 60 ? m + "분" : m / 60 + "시간 " + m % 60 + "분"; }
    public String title() { return dist <= mode.now && turn != 201 ? "지금 " + Turn.name(turn) : Turn.name(turn); }
}
