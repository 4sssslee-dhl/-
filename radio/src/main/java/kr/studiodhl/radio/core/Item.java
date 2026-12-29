package kr.studiodhl.radio.core;
import java.util.Objects;
/** 목록 한 줄. RADIO: url=방송 주소, SHOW: url=RSS 주소, EPISODE: url=소리 파일. */
public final class Item {
    public enum Kind { RADIO, SHOW, EPISODE, MENU }
    public final Kind kind; public final String title, sub, url; public final boolean hls;
    public Item(Kind kind, String title, String sub, String url, boolean hls) { this.kind = kind; this.title = clean(title); this.sub = clean(sub); this.url = url; this.hls = hls; }
    public static Item menu(String title, String sub) { return new Item(Kind.MENU, title, sub, title, false); }
    static String clean(String s) { return s == null ? "" : s.replaceAll("[\\s\\p{Cntrl}]+", " ").trim(); }
    /** 저장용 한 줄 */
    public String save() { return kind + "\t" + title + "\t" + sub + "\t" + url + "\t" + hls; }
    public static Item load(String s) { String[] p = s.split("\t", -1); return new Item(Kind.valueOf(p[0]), p[1], p[2], p[3], Boolean.parseBoolean(p[4])); }
    @Override public boolean equals(Object o) { return o instanceof Item && ((Item) o).url.equals(url) && ((Item) o).kind == kind; }
    @Override public int hashCode() { return Objects.hash(kind, url); }
}
