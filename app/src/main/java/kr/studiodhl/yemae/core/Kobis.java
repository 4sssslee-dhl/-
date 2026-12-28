package kr.studiodhl.yemae.core;
import java.io.*;
import java.net.*;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;

/** KOBIS 실시간 예매율 읽기. 앞 방법이 안 되면 다음 방법으로 넘어간다. */
public final class Kobis {
    static final String BASE = "https://www.kobis.or.kr/kobis/";
    static final String PAGE = BASE + "business/stat/boxs/findRealTicketList.do";
    static final int MAX = 50;

    public static List<Row> fetch() throws IOException {
        IOException last = null;
        try { List<Row> r = parseTable(text(get(PAGE + "?dmlMode=excel&allMovieYn=Y&loadEnd=0", null, null))); if (r.size() >= 5) return r; } catch (IOException e) { last = e; }
        try {
            String[] cookie = {null};
            String html = text(get(PAGE, null, cookie));
            List<Row> r = parseTable(text(get(PAGE, form(html), cookie))); if (r.size() >= 5) return r;
        } catch (IOException e) { last = e; }
        try { List<Row> r = parseMobile(text(get(BASE + "mobile/main/findRealTicketList.do", null, null))); if (!r.isEmpty()) return r; } catch (IOException e) { last = e; }
        throw last != null ? last : new IOException("KOBIS 표를 읽지 못했습니다");
    }

    static byte[] get(String url, String body, String[] cookie) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000); c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) YemaeGlass/1.0");
        c.setRequestProperty("Referer", PAGE);
        if (cookie != null && cookie[0] != null) c.setRequestProperty("Cookie", cookie[0]);
        try {
            if (body != null) {
                c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            }
            if (c.getResponseCode() != 200) throw new IOException("KOBIS 응답 " + c.getResponseCode());
            if (cookie != null && cookie[0] == null) {
                StringBuilder b = new StringBuilder();
                for (Map.Entry<String, List<String>> h : c.getHeaderFields().entrySet())
                    if ("Set-Cookie".equalsIgnoreCase(h.getKey())) for (String v : h.getValue()) b.append(b.length() > 0 ? "; " : "").append(v.split(";")[0]);
                if (b.length() > 0) cookie[0] = b.toString();
            }
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] buf = new byte[8192];
            try (InputStream in = c.getInputStream()) { for (int n; (n = in.read(buf)) > 0; ) { o.write(buf, 0, n); if (o.size() > 5_000_000) throw new IOException("응답이 너무 큽니다"); } }
            return o.toByteArray();
        } finally { c.disconnect(); }
    }

    static String text(byte[] b) {
        try { return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString(); }
        catch (CharacterCodingException e) { return new String(b, Charset.forName("EUC-KR")); }
    }

    /** 페이지의 숨은 입력값(보안 토큰 포함)을 그대로 되돌려 보내 검색한다. */
    static String form(String html) throws IOException {
        Map<String, String> f = new LinkedHashMap<>();
        Matcher m = Pattern.compile("<input\\b[^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        while (m.find()) { String t = m.group(), n = attr(t, "name"); if ("hidden".equalsIgnoreCase(attr(t, "type")) && n != null) { String v = attr(t, "value"); f.put(n, v == null ? "" : clean(v)); } }
        f.put("dmlMode", "search"); f.put("allMovieYn", "Y"); f.put("loadEnd", "0");
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : f.entrySet()) b.append(b.length() > 0 ? "&" : "").append(URLEncoder.encode(e.getKey(), "UTF-8")).append('=').append(URLEncoder.encode(e.getValue(), "UTF-8"));
        return b.toString();
    }
    static String attr(String tag, String name) {
        Matcher m = Pattern.compile("\\b" + name + "\\s*=\\s*(\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE).matcher(tag);
        return m.find() ? (m.group(2) != null ? m.group(2) : m.group(3)) : null;
    }
    static String clean(String s) {
        s = s.replaceAll("(?s)<!--.*?-->|<[^>]*>", " ").replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&#039;", "'").replace("&amp;", "&");
        return s.replaceAll("[\\s\\u00a0]+", " ").trim();
    }

    /** 열: 순위, 영화명, 개봉일, 예매율, 예매매출액, 누적매출액, 예매관객수, 누적관객수 */
    static List<Row> parseTable(String html) {
        List<Row> out = new ArrayList<>();
        Matcher tr = Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>").matcher(html);
        while (tr.find() && out.size() < MAX) {
            List<String> c = new ArrayList<>();
            Matcher td = Pattern.compile("(?is)<td\\b([^>]*)>(.*?)</td>").matcher(tr.group(1));
            while (td.find()) { c.add(clean(td.group(2))); }
            if (c.size() < 7 || !c.get(0).matches("\\d+") || !c.get(3).matches("[\\d.]+\\s*%?")) continue;
            try { out.add(new Row(Integer.parseInt(c.get(0)), c.get(1), c.get(2), Double.parseDouble(c.get(3).replaceAll("[^\\d.]", "")), Long.parseLong(c.get(6).replaceAll("\\D", "")))); }
            catch (NumberFormatException ignored) { }
        }
        return out;
    }
    /** 모바일 첫 화면: 5위까지만 나온다. */
    static List<Row> parseMobile(String html) {
        List<Row> out = new ArrayList<>(); String title = null;
        String body = html.replaceAll("(?is)<(script|style)\\b.*?</\\1>", " ").replaceAll("(?i)</?(strong|b|em|span|i|a)\\b[^>]*>", " ");
        StringBuilder pend = new StringBuilder();
        for (String l : body.replaceAll("[\\r\\n]+", " ").split("<[^>]*>")) {
            l = clean(l); if (l.isEmpty()) continue;
            pend.append(' ').append(l);
            Matcher m = Pattern.compile("예매율[^\\d]*([\\d.]+)\\s*%[^\\d]*([\\d,]+)\\s*명").matcher(pend);
            if (m.find()) {
                String own = clean(pend.substring(0, m.start())); 
                if (title == null) title = own;
                if (title != null && !title.isEmpty()) out.add(new Row(out.size() + 1, title.replaceFirst("^\\d+\\s*[.위]\\s*", "").replaceFirst("\\s*\\([^()가-힣]*[A-Za-z][^()가-힣]*\\)\\s*$", ""), "", Double.parseDouble(m.group(1)), Long.parseLong(m.group(2).replace(",", ""))));
                pend.setLength(0); title = null;
            } else if (!l.contains("예매율") && !l.matches("[\\d.,%위 ()명]+")) { title = l; if (pend.indexOf("예매율") < 0) pend.setLength(0); }
        }
        return out;
    }
}
