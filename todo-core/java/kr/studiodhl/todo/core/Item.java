package kr.studiodhl.todo.core;
import java.util.*;
/** 할 일 또는 오늘 일정 한 줄. 일정(event)은 체크할 수 없다. */
public final class Item {
    public final long id; public final String text; public final boolean event; public boolean done; public String day = "";   // day: 완료한 날
    public Item(long id, String text, boolean event, boolean done) { this.id = id; this.text = text.replaceAll("[\\t\\r\\n]+", " ").trim(); this.event = event; this.done = done; }
    private String row() { return id + "\t" + (event ? "E" : "T") + "\t" + (done ? 1 : 0) + "\t" + day + "\t" + text; }
    private static Item read(String[] f, int i) { Item t = new Item(Long.parseLong(f[i]), f[i + 4], f[i + 1].equals("E"), f[i + 2].equals("1")); t.day = f[i + 3]; return t; }
    public static String save(List<Item> l) { StringBuilder b = new StringBuilder(); for (Item i : l) b.append(i.row()).append('\n'); return b.toString(); }
    public static List<Item> load(String s) { List<Item> l = new ArrayList<>(); for (String r : s.split("\n")) { String[] f = r.split("\t", -1); if (f.length == 5) try { l.add(read(f, 0)); } catch (NumberFormatException ignored) { } } return l; }

    // 주고받는 줄 — 휴대폰→안경: L(목록 전체), A(체크 받았음) / 안경→휴대폰: D(체크)
    public static final UUID ID = UUID.fromString("b3a6e0f2-52c1-4a0d-9a7e-7c5d1e90ab42");
    public static String pack(List<Item> l) { StringBuilder b = new StringBuilder("L"); for (Item i : l) b.append('\t').append(i.row()); return b.append('\n').toString(); }
    public static List<Item> unpack(String line) {
        String[] f = line.split("\t", -1); if (!f[0].equals("L") || (f.length - 1) % 5 != 0) return null;
        List<Item> l = new ArrayList<>(); try { for (int i = 1; i < f.length; i += 5) l.add(read(f, i)); } catch (NumberFormatException e) { return null; } return l;
    }
    public static String mark(char kind, long id, boolean done) { return kind + "\t" + id + "\t" + (done ? 1 : 0) + "\n"; }
    /** {번호, 완료 0/1} 또는 null */
    public static long[] marked(char kind, String line) { String[] f = line.split("\t"); try { return f.length == 3 && f[0].equals("" + kind) ? new long[]{Long.parseLong(f[1]), Long.parseLong(f[2])} : null; } catch (NumberFormatException e) { return null; } }
}
