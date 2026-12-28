package kr.studiodhl.nav.core;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
final class Net {
    static final class Code extends IOException { final int code; Code(int c) { super("응답 오류 " + c); code = c; } }
    static String call(String url, String body, String type, String appKey) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000); c.setReadTimeout(25000);
        c.setRequestProperty("Accept", "application/json"); c.setRequestProperty("User-Agent", "yemae-glass-nav/1.1 (+https://github.com/4sssslee-dhl)");
        if (appKey != null) c.setRequestProperty("appKey", appKey);
        try {
            if (body != null) { c.setDoOutput(true); c.setRequestProperty("Content-Type", type); try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); } }
            int code = c.getResponseCode(); if (code == 204) return ""; if (code != 200) throw new Code(code);
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384];
            try (InputStream in = c.getInputStream()) { for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > 12_000_000) throw new IOException("응답이 너무 큽니다"); } }
            return new String(o.toByteArray(), StandardCharsets.UTF_8);
        } finally { c.disconnect(); }
    }
}
