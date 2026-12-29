package kr.studiodhl.radio.core;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
public class CatalogTest {
    @Test public void feed() throws Exception {
        String x = "<?xml version='1.0' encoding='UTF-8'?><rss xmlns:itunes='x'><channel><title>방송</title><item><title>옛 회차</title><pubDate>Mon, 01 Dec 2025 09:00:00 +0900</pubDate><itunes:duration>1:02:03</itunes:duration><enclosure url='http://a/1.mp3'/></item><item><title><![CDATA[새 & 회차]]></title><pubDate>Tue, 02 Dec 2025 09:00:00 GMT</pubDate><itunes:duration>600</itunes:duration><enclosure url='https://a/2.mp3?x=1&amp;y=2'/></item><item><title>소리 없음</title></item></channel></rss>";
        List<Item> l = Catalog.episodes(new ByteArrayInputStream(x.getBytes(StandardCharsets.UTF_8)), "방송");
        assertEquals(2, l.size()); assertEquals("새 & 회차", l.get(0).title); assertEquals("25.12.2 · 10분", l.get(0).sub); assertEquals("https://a/2.mp3?x=1&y=2", l.get(0).url); assertEquals("25.12.1 · 62분", l.get(1).sub);
        assertEquals(l.get(0), Item.load(l.get(0).save()));
    }
    @Test public void spoken() { assertEquals("KBS 클래식 FM", Catalog.latin("케이비에스 클래식 에프엠")); assertEquals("MBC", Catalog.latin("엠비씨")); assertEquals("KBS 1", Catalog.latin("케이비에스 원")); assertEquals("응원 투수", Catalog.latin("응원 투수")); }
    @Test public void closed() { assertFalse(Catalog.open("http://pod.ssenhosting.com/rss/a")); assertFalse(Catalog.open("https://www.podbbang.com/a.xml")); assertTrue(Catalog.open("https://minicast.imbc.com/PodCast/pod.aspx?code=1")); }
    @Test public void words() { assertEquals("뉴스공장", Speech.toQuery("뉴스공장 들려줘.")); }

    @Test public void stations() {
        String j = "[{'name':'AFN','url_resolved':'http://a/1','lastcheckok':1},{'name':'EBS TV-1','url_resolved':'http://a/2','lastcheckok':1},{'name':'KBS','url_resolved':'https://a/3.m3u8?Policy=x','lastcheckok':1},{'name':'CBS 음악 FM','url_resolved':'https://a/4.m3u8','lastcheckok':1,'hls':1}]".replace('\'', '"');
        List<Item> l = Catalog.stations(j); assertEquals(2, l.size()); assertEquals("CBS 음악 FM", l.get(0).title); assertTrue(l.get(0).hls); assertEquals("AFN", l.get(1).title);
    }
    /** 앱이 쓰는 공개 목록이 실제로 살아 있는지. LIVE=1일 때만. */
    @Test public void live() throws Exception {
        if (System.getenv("LIVE") == null) return;
        List<Item> radio = Catalog.radio(); System.out.println("RADIO " + radio.size());
        for (Item i : radio.subList(0, Math.min(70, radio.size()))) System.out.println("  " + ok(i.url) + " | " + i.title + " | " + i.hls + " | " + i.url);
        for (Object[] g : new Object[][]{{"CHART", Catalog.chart()}, {"영화", Catalog.podcasts("영화")}, {"SEARCH 케이비에스", Catalog.search("케이비에스")}, {"SEARCH 이동진", Catalog.search("이동진")}}) {
            @SuppressWarnings("unchecked") List<Item> l = (List<Item>) g[1]; System.out.println(g[0] + " " + l.size()); assertFalse(l.isEmpty()); int n = 0;
            for (Item i : l) { if (n++ >= 25) break; if (i.kind != Item.Kind.SHOW) { System.out.println("  RADIO | " + i.title); continue; } String r; try { List<Item> e = Catalog.episodes(i); r = e.size() + " " + (e.isEmpty() ? "" : ok(e.get(0).url) + " " + e.get(0).sub); } catch (IOException x) { r = "FAIL " + x.getMessage(); } System.out.println("  " + r + " | " + i.title + " | " + i.url); }
        }
    }
    private static String ok(String url) { try (InputStream in = Catalog.stream(url)) { byte[] b = new byte[2000]; int n = in.read(b); return n > 0 ? "OK" : "EMPTY"; } catch (Exception e) { return "FAIL(" + e.getMessage() + ")"; } }
}
