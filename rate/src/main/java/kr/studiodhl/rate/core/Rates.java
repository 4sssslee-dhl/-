package kr.studiodhl.rate.core;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/** 달러·유로 환율. 실시간: Coinbase 공개 환율, 지난 흐름: 유럽중앙은행 고시(Frankfurter). 둘 다 키가 필요 없다. */
public final class Rates {
    public volatile double usd, eur; public volatile long at;                      // 실시간 값과 받은 시각
    public volatile List<String> days = new ArrayList<>(); public volatile List<double[]> past = new ArrayList<>(); // 고시일, {달러, 유로}

    public void live() throws IOException { live(get("https://api.coinbase.com/v2/exchange-rates?currency=USD"), System.currentTimeMillis()); }
    void live(String json, long now) throws IOException {
        Map<String, Object> r = Json.map(Json.map(Json.map(Json.parse(json)).get("data")).get("rates")); double k = Json.num(r.get("KRW"), 0), e = Json.num(r.get("EUR"), 0);
        if (k < 100 || k > 10000 || e < .2 || e > 5) throw new IOException("환율 값이 이상합니다"); usd = k; eur = k / e; at = now;
    }
    public void history() throws IOException { history(get("https://api.frankfurter.dev/v1/" + LocalDate.now().minusDays(45) + "..?base=USD&symbols=KRW,EUR")); }
    void history(String json) {
        List<String> d = new ArrayList<>(); List<double[]> p = new ArrayList<>();
        for (Map.Entry<String, Object> e : new TreeMap<>(Json.map(Json.map(Json.parse(json)).get("rates"))).entrySet()) { Map<String, Object> m = Json.map(e.getValue()); double k = Json.num(m.get("KRW"), 0), u = Json.num(m.get("EUR"), 0); if (k > 0 && u > 0) { d.add(e.getKey()); p.add(new double[]{k, k / u}); } }
        int s = Math.max(0, d.size() - 22); if (!d.isEmpty()) { past = new ArrayList<>(p.subList(s, p.size())); days = new ArrayList<>(d.subList(s, d.size())); }
    }
    private static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(8000); c.setReadTimeout(10000); c.setUseCaches(false); c.setRequestProperty("Accept", "application/json"); c.setRequestProperty("User-Agent", "yemae-glass-rate/1.0");
        try {
            if (c.getResponseCode() != 200) throw new IOException("응답 " + c.getResponseCode());
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; try (InputStream in = c.getInputStream()) { for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); }
            return new String(o.toByteArray(), StandardCharsets.UTF_8);
        } finally { c.disconnect(); }
    }
}
