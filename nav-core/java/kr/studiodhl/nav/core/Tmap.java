package kr.studiodhl.nav.core;
import java.io.*;
import java.net.*;
import java.util.*;

/** TMAP Open API: 장소 검색과 경로. */
public final class Tmap {
    private static final String BASE = "https://apis.openapi.sk.com/tmap/";
    public static final class Place {
        public final String name, addr; public final double lat, lon;
        public Place(String n, String a, double lat, double lon) { name = n; addr = a; this.lat = lat; this.lon = lon; }
    }
    public static List<Place> search(String key, String word, double lat, double lon) throws IOException {
        String u = BASE + "pois?version=1&count=15&searchType=all&reqCoordType=WGS84GEO&resCoordType=WGS84GEO&searchKeyword=" + URLEncoder.encode(word, "UTF-8");
        if (lat != 0) u += "&centerLat=" + lat + "&centerLon=" + lon;
        return places(call(key, u, null));
    }
    static List<Place> places(String json) {
        List<Place> out = new ArrayList<>(); if (json.trim().isEmpty()) return out;
        Map<String, Object> pois = Json.map(Json.map(Json.map(Json.parse(json)).get("searchPoiInfo")).get("pois"));
        for (Object o : Json.list(pois.get("poi"))) {
            Map<String, Object> p = Json.map(o);
            double la = Json.num(p.get("frontLat"), 0), lo = Json.num(p.get("frontLon"), 0);
            if (la == 0) { la = Json.num(p.get("noorLat"), 0); lo = Json.num(p.get("noorLon"), 0); }
            if (la == 0) continue;
            StringBuilder a = new StringBuilder();
            for (String k : new String[]{"upperAddrName", "middleAddrName", "lowerAddrName", "roadName", "firstBuildNo"}) { String v = Json.str(p.get(k)); if (!v.isEmpty()) a.append(a.length() > 0 ? " " : "").append(v); }
            out.add(new Place(Json.str(p.get("name")), a.toString(), la, lo));
        }
        return out;
    }
    /** 걷기·자동차는 티맵, 자전거는 자전거 길찾기(OSRM). 티맵에는 자전거 경로가 없다. */
    public static Route route(Mode m, String key, double lat, double lon, Place to) throws IOException {
        Route r = null;
        if (m == Mode.BIKE) {
            try { r = Bike.route(lat, lon, to); } catch (IOException | IllegalArgumentException ignored) { }
            if (r == null || r.pts.size() < 2) { r = tmap("routes/pedestrian", 30, key, lat, lon, to); r.seconds = r.length() / 4.2; r.note = "자전거길 대신 보행로로 안내"; }
        } else r = tmap(m == Mode.CAR ? "routes" : "routes/pedestrian", 0, key, lat, lon, to);
        if (r.pts.size() < 2) throw new IOException("갈 수 있는 경로가 없습니다");
        return r;
    }
    private static Route tmap(String path, int option, String key, double lat, double lon, Place to) throws IOException {
        String b = "{\"startX\":" + lon + ",\"startY\":" + lat + ",\"endX\":" + to.lon + ",\"endY\":" + to.lat
                + ",\"startName\":\"" + URLEncoder.encode("출발", "UTF-8") + "\",\"endName\":\"" + URLEncoder.encode("도착", "UTF-8")
                + "\",\"reqCoordType\":\"WGS84GEO\",\"resCoordType\":\"WGS84GEO\",\"searchOption\":\"" + option + "\",\"sort\":\"index\"}";
        return Route.parse(call(key, BASE + path + "?version=1", b));
    }
    private static String call(String key, String url, String body) throws IOException {
        try { return Net.call(url, body, "application/json", key); }
        catch (Net.Code e) {
            if (e.code == 401 || e.code == 403) throw new IOException("티맵 앱키가 맞지 않거나 TMAP 상품을 신청하지 않았습니다 (" + e.code + ")");
            if (e.code == 429) throw new IOException("오늘 무료 사용량을 다 썼습니다");
            throw new IOException("티맵 응답 오류 " + e.code);
        }
    }
}
