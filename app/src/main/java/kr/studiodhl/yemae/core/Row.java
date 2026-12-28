package kr.studiodhl.yemae.core;

public final class Row {
    public final int rank; public final String title; public final String open; public final double rate; public final long count;
    public Row(int rank, String title, String open, double rate, long count) {
        this.rank = rank; this.title = title; this.open = open; this.rate = rate; this.count = count;
    }
    /** 띄어쓰기·문장부호가 달라도 같은 영화로 본다. */
    public static String norm(String t) { return t.replaceAll("[^\\p{L}\\p{N}]", "").toLowerCase(); }
    public String key() { return norm(title); }
}
