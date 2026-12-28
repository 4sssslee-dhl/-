package kr.studiodhl.yemae.core;
import java.util.*;

/** 한 시점의 예매율 표. */
public final class Snap {
    public final long at; public final List<Row> rows;
    public Snap(long at, List<Row> rows) { this.at = at; this.rows = rows; }
    public Row find(String key) { for (Row r : rows) if (r.key().equals(key)) return r; return null; }

    public static String save(List<Snap> all) {
        StringBuilder b = new StringBuilder();
        for (Snap s : all) {
            b.append("S\t").append(s.at).append('\n');
            for (Row r : s.rows) b.append(r.rank).append('\t').append(r.title).append('\t').append(r.open).append('\t').append(r.rate).append('\t').append(r.count).append('\n');
        }
        return b.toString();
    }
    public static List<Snap> load(String text) {
        List<Snap> out = new ArrayList<>(); List<Row> cur = null;
        for (String l : text.split("\n")) {
            String[] f = l.split("\t", -1);
            try {
                if (f.length == 2 && f[0].equals("S")) { cur = new ArrayList<>(); out.add(new Snap(Long.parseLong(f[1]), cur)); }
                else if (f.length == 5 && cur != null) cur.add(new Row(Integer.parseInt(f[0]), f[1], f[2], Double.parseDouble(f[3]), Long.parseLong(f[4])));
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }
    /** 비교 기준: 1시간 넘게 지난 것 중 가장 최근. */
    public static Snap before(List<Snap> all, Snap now) {
        for (int i = all.size() - 1; i >= 0; i--) if (now.at - all.get(i).at >= 3600_000L) return all.get(i);
        return null;
    }
    public static final double SHARP = 1.0, SHARP_MINE = 0.5;
    /** 10위 안에서 예매율이 크게 움직인 영화를 한 줄씩. 내 영화는 더 작은 변화도 잡는다. */
    public static List<String> alerts(Snap now, Snap prev, String mine) {
        List<String> out = new ArrayList<>(); if (prev == null) return out;
        for (Row r : now.rows) {
            boolean my = r.key().equals(mine); if (r.rank > 10 && !my) continue;
            Row p = prev.find(r.key()); if (p == null) continue;
            double d = Math.round((r.rate - p.rate) * 10) / 10.0;
            if (Math.abs(d) >= (my ? SHARP_MINE : SHARP)) {
                String line = r.title + " " + (d > 0 ? "▲" : "▼") + String.format(Locale.US, "%.1f", Math.abs(d)) + "%p → " + r.rate + "%";
                if (my) out.add(0, line); else out.add(line);
            }
        }
        return out;
    }
}
