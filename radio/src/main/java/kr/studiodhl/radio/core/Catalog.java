package kr.studiodhl.radio.core;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.*;
import java.util.*;
import java.util.regex.Pattern;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** 공개 목록에서 방송을 찾는다. 라디오: Radio Browser, 팟캐스트: 애플 팟캐스트 검색과 각 방송의 공개 RSS. 모두 키가 필요 없다. */
public final class Catalog {
    public static final String AGENT = "StudioDHL-GlassRadio/1.0 (+https://github.com/4sssslee-dhl/-)";
    private static final String[] RADIO = {"https://de1.api.radio-browser.info", "https://all.api.radio-browser.info", "https://de2.api.radio-browser.info", "https://fi1.api.radio-browser.info"};
    private static List<Item> radio;

    public static synchronized List<Item> radio() throws IOException {
        if (radio != null) return radio;
        IOException bad = null;
        for (String host : RADIO) try { List<Item> l = stations(text(host + "/json/stations/bycountrycodeexact/KR?hidebroken=true&order=clickcount&reverse=true&limit=300")); if (!l.isEmpty()) return radio = l; } catch (IOException | IllegalArgumentException e) { bad = new IOException(e); }
        throw bad != null ? bad : new IOException("라디오 목록이 비었습니다");
    }
    static List<Item> stations(String json) {
        List<Item> out = new ArrayList<>(); Set<String> seen = new HashSet<>();
        for (Object o : Json.list(Json.parse(json))) {
            Map<String, Object> m = Json.map(o); String url = Json.str(m.get("url_resolved")), name = Item.clean(Json.str(m.get("name"))), codec = Json.str(m.get("codec")).toUpperCase(Locale.ROOT);
            if (url.isEmpty()) url = Json.str(m.get("url"));
            if (!url.startsWith("http") || name.isEmpty() || Json.num(m.get("lastcheckok"), 0) != 1 || codec.contains("H.26") || JUNK.matcher(name).find() || SIGNED.matcher(url).find() || !seen.add(key(name)) || !seen.add(url)) continue;
            for (String[] n : NAMES) if (name.equals(n[0])) name = n[1];
            out.add(new Item(Item.Kind.RADIO, name, "라디오", url, Json.num(m.get("hls"), 0) == 1 || url.contains(".m3u8")));
        }
        out.sort(Comparator.comparingInt(i -> rank(i.title))); return out;
    }
    private static final Pattern JUNK = Pattern.compile("\\bTV\\b|Television|파워라디오 \\[|tune in|^gukak$", Pattern.CASE_INSENSITIVE);
    /** 방송사가 잠깐만 열어 주는 주소. 곧 끊기고 방송사가 정한 길도 아니라서 뺀다. */
    private static final Pattern SIGNED = Pattern.compile("[?&](token|Policy|Signature|Expires|hdnts)=", Pattern.CASE_INSENSITIVE);
    private static final String[][] NAMES = {{"Gugak FM", "국악방송"}, {"CPBC", "가톨릭평화방송"}, {"BBS FM", "BBS 불교방송"}, {"Arirang Radio", "아리랑 라디오"}, {"MBC Munhwa Bangsong FM 4U", "MBC FM4U"}};
    private static final String[] FIRST = {"CBS 음악", "CBS 표준", "YTN", "MBC FM4U", "TBS FM", "EBS FM", "CBS JOY", "국악", "BBS", "경인방송", "OBS", "TBN", "국방", "가톨릭", "FEBC", "MBC", "아리랑", "TBS"};
    static int rank(String name) { for (int i = 0; i < FIRST.length; i++) if (name.contains(FIRST[i])) return i; return name.matches(".*[가-힣].*") ? 50 : 60; }
    /** 한국 인기 순위 */
    public static List<Item> chart() throws IOException {
        StringBuilder ids = new StringBuilder(); List<String> order = new ArrayList<>();
        for (Object o : Json.list(Json.map(Json.map(Json.parse(text("https://rss.marketingtools.apple.com/api/v2/kr/podcasts/top/100/podcasts.json"))).get("feed")).get("results"))) { String id = Json.str(Json.map(o).get("id")); order.add(id); ids.append(ids.length() > 0 ? "," : "").append(id); }
        if (order.isEmpty()) throw new IOException("순위가 비었습니다");
        Map<String, Item> found = new HashMap<>(); shows(text("https://itunes.apple.com/lookup?country=KR&entity=podcast&id=" + ids), found);
        List<Item> out = new ArrayList<>(); for (String id : order) if (found.containsKey(id)) out.add(found.get(id));
        return out;
    }
    public static List<Item> podcasts(String term) throws IOException { return shows(text("https://itunes.apple.com/search?country=KR&media=podcast&entity=podcast&limit=40&term=" + URLEncoder.encode(term, "UTF-8")), new LinkedHashMap<>()); }
    static List<Item> shows(String json, Map<String, Item> byId) {
        for (Object o : Json.list(Json.map(Json.parse(json)).get("results"))) {
            Map<String, Object> m = Json.map(o); String feed = Json.str(m.get("feedUrl"));
            if (feed.startsWith("http") && open(feed)) byId.put(Json.str(m.get("collectionId")), new Item(Item.Kind.SHOW, Json.str(m.get("collectionName")), Json.str(m.get("artistName")), feed, false));
        }
        return new ArrayList<>(byId.values());
    }
    /** 팟빵은 다른 앱이 가져가지 못하게 막아 둔 곳이라 목록에서 뺀다. */
    static boolean open(String feed) { try { String h = new URL(feed).getHost(); return !h.isEmpty() && !h.endsWith("podbbang.com") && !h.endsWith("ssenhosting.com"); } catch (MalformedURLException e) { return false; } }

    /** 라디오 이름과 팟캐스트를 함께 찾는다. */
    public static List<Item> search(String said) throws IOException {
        String q = latin(said), k = key(q).replaceAll("(라디오|방송|에프엠)$", ""); LinkedHashSet<Item> out = new LinkedHashSet<>(); IOException bad = null;
        try { for (Item i : radio()) { String n = key(i.title); if (!k.isEmpty() && (n.contains(k) || all(n, q))) out.add(i); } } catch (IOException e) { bad = e; }
        try { out.addAll(podcasts(said)); if (!q.equals(said)) out.addAll(podcasts(q)); } catch (IOException | IllegalArgumentException e) { bad = new IOException(e); }
        if (out.isEmpty() && bad != null) throw bad;
        return new ArrayList<>(out);
    }
    private static boolean all(String name, String q) { for (String w : q.split(" ")) if (!name.contains(key(w))) return false; return true; }
    static String key(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }
    private static final String[][] SPOKEN = {{"제이티비[씨시]", "JTBC"}, {"케이비에스", "KBS"}, {"엠비[씨시]", "MBC"}, {"에스비에스", "SBS"}, {"[씨시]비에스", "CBS"}, {"티비에스", "TBS"}, {"티비엔", "TBN"}, {"이비에스", "EBS"}, {"비비에스", "BBS"}, {"와이티엔", "YTN"}, {"에프엠", "FM"}, {"원(?=$| )", "1"}, {"투(?=$| )", "2"}};
    static String latin(String s) { for (String[] r : SPOKEN) s = s.replaceAll((r[1].length() == 1 ? "(?<= )" : "") + r[0], r[1]); return s; }

    /** 새 회차부터 60개 */
    public static List<Item> episodes(Item show) throws IOException { try (InputStream in = stream(show.url)) { return episodes(in, show.title); } }
    static List<Item> episodes(InputStream in, String show) throws IOException {
        List<Item> out = new ArrayList<>(); Map<Item, Long> when = new HashMap<>(); SAXException done = new SAXException("done");
        try {
            SAXParserFactory.newInstance().newSAXParser().parse(in, new DefaultHandler() {
                StringBuilder t; boolean item; String title, date, url, length;
                @Override public InputSource resolveEntity(String a, String b) { return new InputSource(new StringReader("")); }
                @Override public void startElement(String u, String l, String q, Attributes a) {
                    if (q.equals("item")) { item = true; title = date = length = ""; url = null; }
                    else if (item && q.equals("enclosure") && url == null) url = a.getValue("url");
                    t = item && (q.equals("title") || q.equals("pubDate") || q.equals("itunes:duration")) ? new StringBuilder() : null;
                }
                @Override public void characters(char[] c, int s, int n) { if (t != null) t.append(c, s, n); }
                @Override public void endElement(String u, String l, String q) throws SAXException {
                    if (t != null) { if (q.equals("title")) title = t.toString(); else if (q.equals("pubDate")) date = t.toString(); else length = t.toString(); t = null; }
                    if (!q.equals("item")) return;
                    item = false; if (url == null || !url.trim().startsWith("http")) return;
                    long at = date(date); String day = at == 0 ? "" : day(at), len = length(length);
                    Item e = new Item(Item.Kind.EPISODE, title, day + (day.isEmpty() || len.isEmpty() ? "" : " · ") + len, url.trim(), url.contains(".m3u8")); out.add(e); when.put(e, at);
                    if (out.size() >= 400) throw done;
                }
            });
        } catch (SAXException e) { if (e != done && out.isEmpty()) throw new IOException("방송 목록을 읽지 못했습니다", e); } catch (javax.xml.parsers.ParserConfigurationException e) { throw new IOException(e); }
        out.sort((a, b) -> Long.compare(when.get(b), when.get(a))); return new ArrayList<>(out.subList(0, Math.min(60, out.size())));
    }
    static long date(String s) { for (String f : new String[]{"EEE, d MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm:ss z", "d MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm Z"}) try { return new SimpleDateFormat(f, Locale.US).parse(s.trim()).getTime(); } catch (ParseException ignored) { } return 0; }
    private static String day(long at) { SimpleDateFormat f = new SimpleDateFormat("yy.M.d", Locale.KOREA); f.setTimeZone(TimeZone.getTimeZone("Asia/Seoul")); return f.format(new Date(at)); }
    static String length(String s) { try { long n = 0; for (String p : s.trim().split(":")) n = n * 60 + (long) Double.parseDouble(p); return n < 60 ? "" : n / 60 + "분"; } catch (NumberFormatException e) { return ""; } }

    private static String text(String url) throws IOException { try (InputStream in = stream(url)) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); return new String(o.toByteArray(), StandardCharsets.UTF_8); } }
    static InputStream stream(String url) throws IOException {
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(10000); c.setReadTimeout(20000); c.setInstanceFollowRedirects(false); c.setRequestProperty("User-Agent", AGENT);
            int code = c.getResponseCode();
            if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) { url = new URL(new URL(url), c.getHeaderField("Location")).toString(); c.disconnect(); continue; }
            if (code != 200) { c.disconnect(); throw new IOException("응답 " + code); }
            return new BufferedInputStream(c.getInputStream());
        }
        throw new IOException("주소가 계속 바뀝니다");
    }
}
