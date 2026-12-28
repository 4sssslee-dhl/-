package kr.studiodhl.nav.core;
import java.io.IOException;
import java.util.*;
/** 자전거 경로: FOSSGIS가 운영하는 공개 OSRM 서버(오픈스트리트맵 자료). */
final class Bike {
    static Route route(double lat, double lon, Tmap.Place to) throws IOException {
        return parse(Net.call(String.format(Locale.US, "https://routing.openstreetmap.de/routed-bike/route/v1/driving/%.6f,%.6f;%.6f,%.6f?steps=true&geometries=geojson&overview=false", lon, lat, to.lon, to.lat), null, null, null));
    }
    static Route parse(String json) {
        Route r = new Route(); List<Object> rs = Json.list(Json.map(Json.parse(json)).get("routes")); if (rs.isEmpty()) return r;
        for (Object leg : Json.list(Json.map(rs.get(0)).get("legs"))) for (Object o : Json.list(Json.map(leg).get("steps"))) {
            Map<String, Object> st = Json.map(o), m = Json.map(st.get("maneuver")); String name = Json.str(st.get("name"));
            r.guides.add(new Route.Guide(code(Json.str(m.get("type")), Json.str(m.get("modifier"))), name.isEmpty() ? "" : name + " 방면", r.length()));
            for (Object q : Json.list(Json.map(st.get("geometry")).get("coordinates"))) { List<Object> v = Json.list(q); if (v.size() > 1) r.add(Json.num(v.get(1), 0), Json.num(v.get(0), 0)); }
        }
        r.seconds = r.length() / 4.2;   // 시속 15km. 서버의 자전거 시간은 믿기 어렵다
        return r;
    }
    private static int code(String type, String mod) {
        if (type.equals("arrive")) return 201; if (type.equals("depart")) return 200; if (type.equals("new name") || type.equals("notification")) return 11;
        switch (mod) { case "left": return 12; case "right": return 13; case "uturn": return 14; case "sharp left": return 16; case "slight left": return 17; case "slight right": return 18; case "sharp right": return 19; default: return 11; }
    }
}
