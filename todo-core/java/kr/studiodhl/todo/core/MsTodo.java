package kr.studiodhl.todo.core;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Microsoft To Do (Microsoft Graph). 로그인은 기기 코드 방식이라 비밀번호를 이 앱에 넣지 않는다. */
public final class MsTodo {
    public static final class Reply { public final int code; public final Map<String, Object> json; Reply(int c, Map<String, Object> j) { code = c; json = j; } public String get(String k) { return Json.str(json.get(k)); } }
    /** 할 일 하나와 그 위치 */
    public static final class Task { public final String list, id, title, due; public Task(String l, String i, String t, String d) { list = l; id = i; title = t; due = d; } public long key() { return keyOf(id); } }
    public static final class Expired extends IOException { Expired() { super("다시 로그인해 주세요"); } }
    /** 직접 적은 할 일의 번호(시각)와 겹치지 않게 윗자리를 세운다. */
    static long keyOf(String id) { long h = 1125899906842597L; for (int i = 0; i < id.length(); i++) h = 31 * h + id.charAt(i); return (h & 0x3fffffffffffffffL) | 0x4000000000000000L; }

    private static final String LOGIN = "https://login.microsoftonline.com/", GRAPH = "https://graph.microsoft.com/v1.0/me/todo/lists", SCOPE = "https://graph.microsoft.com/Tasks.ReadWrite offline_access";
    private static String tenant(boolean work) { return work ? "organizations" : "consumers"; }
    private static String form(String... kv) throws IOException { StringBuilder b = new StringBuilder(); for (int i = 0; i < kv.length; i += 2) b.append(i > 0 ? "&" : "").append(kv[i]).append('=').append(URLEncoder.encode(kv[i + 1], "UTF-8")); return b.toString(); }
    /** user_code, device_code, verification_uri, interval, expires_in */
    public static Reply code(String client, boolean work) throws IOException { return call("POST", LOGIN + tenant(work) + "/oauth2/v2.0/devicecode", form("client_id", client, "scope", SCOPE), "application/x-www-form-urlencoded", null); }
    public static Reply poll(String client, boolean work, String device) throws IOException { return call("POST", LOGIN + tenant(work) + "/oauth2/v2.0/token", form("grant_type", "urn:ietf:params:oauth:grant-type:device_code", "client_id", client, "device_code", device), "application/x-www-form-urlencoded", null); }
    public static Reply refresh(String client, boolean work, String token) throws IOException {
        Reply r = call("POST", LOGIN + tenant(work) + "/oauth2/v2.0/token", form("grant_type", "refresh_token", "client_id", client, "refresh_token", token, "scope", SCOPE), "application/x-www-form-urlencoded", null);
        if (r.code == 400 && r.get("error").equals("invalid_grant")) throw new Expired(); if (r.code != 200) throw new IOException("로그인 갱신 실패 " + r.code); return r;
    }
    public static List<Task> open(String access) throws IOException {
        List<Task> out = new ArrayList<>();
        for (Object l : pages(GRAPH + "?$top=100", access, 3)) {
            Map<String, Object> m = Json.map(l); if (Json.str(m.get("wellknownListName")).equals("flaggedEmails")) continue; String id = Json.str(m.get("id"));
            out.addAll(tasks(id, pages(GRAPH + "/" + enc(id) + "/tasks?$top=100&$filter=" + URLEncoder.encode("status ne 'completed'", "UTF-8").replace("+", "%20"), access, 2)));
        }
        out.sort(Comparator.comparing((Task t) -> t.due.isEmpty() ? "9" : t.due)); return out.size() > 100 ? new ArrayList<>(out.subList(0, 100)) : out;
    }
    static List<Task> tasks(String list, List<Object> raw) {
        List<Task> out = new ArrayList<>();
        for (Object o : raw) { Map<String, Object> t = Json.map(o); String d = Json.str(Json.map(t.get("dueDateTime")).get("dateTime")); if (Json.str(t.get("status")).equals("completed") || Json.str(t.get("title")).trim().isEmpty()) continue; out.add(new Task(list, Json.str(t.get("id")), Json.str(t.get("title")), d.length() >= 10 ? d.substring(0, 10) : "")); }
        return out;
    }
    public static void mark(String access, String list, String id, boolean done) throws IOException {
        Reply r = call("PATCH", GRAPH + "/" + enc(list) + "/tasks/" + enc(id), "{\"status\":\"" + (done ? "completed" : "notStarted") + "\"}", "application/json", access);
        if (r.code == 401) throw new Expired(); if (r.code != 200 && r.code != 404) throw new IOException("완료 표시 실패 " + r.code);
    }
    private static String enc(String s) throws IOException { return URLEncoder.encode(s, "UTF-8"); }
    private static List<Object> pages(String url, String access, int max) throws IOException {
        List<Object> all = new ArrayList<>();
        for (int i = 0; i < max && url.startsWith("https://graph.microsoft.com/"); i++) { Reply r = call("GET", url, null, null, access); if (r.code == 401) throw new Expired(); if (r.code != 200) throw new IOException("To Do 응답 오류 " + r.code); all.addAll(Json.list(r.json.get("value"))); url = r.get("@odata.nextLink"); }
        return all;
    }
    private static Reply call(String method, String url, String body, String type, String access) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(10000); c.setReadTimeout(20000);
        try {
            c.setRequestMethod(method); c.setRequestProperty("Accept", "application/json");
            if (access != null) { c.setRequestProperty("Authorization", "Bearer " + access); c.setRequestProperty("Prefer", "outlook.timezone=\"Korea Standard Time\""); }
            if (body != null) { c.setDoOutput(true); c.setRequestProperty("Content-Type", type); try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); } }
            int code = c.getResponseCode(); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192];
            try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) { if (in != null) for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); }
            String s = new String(o.toByteArray(), StandardCharsets.UTF_8); Map<String, Object> j = Collections.emptyMap(); try { if (!s.trim().isEmpty()) j = Json.map(Json.parse(s)); } catch (IllegalArgumentException ignored) { }
            return new Reply(code, j);
        } finally { c.disconnect(); }
    }

    /** 보여줄 글: 기한이 있으면 앞에 붙인다. */
    static String label(Task t, String today) { if (t.due.isEmpty()) return t.title; return (t.due.equals(today) ? "[오늘] " : t.due.compareTo(today) < 0 ? "[지남] " : Integer.parseInt(t.due.substring(5, 7)) + "/" + Integer.parseInt(t.due.substring(8, 10)) + " ") + t.title; }
    /** 새로 받은 미완료 목록 + 오늘 여기서 완료한 것. 아직 못 보낸 체크(waiting)는 그대로 지킨다. */
    public static List<Item> merge(List<Item> old, List<Task> open, Map<Long, Boolean> waiting, String today) {
        List<Item> out = new ArrayList<>(); Set<Long> seen = new HashSet<>();
        for (Task t : open) { if (!seen.add(t.key())) continue; boolean d = Boolean.TRUE.equals(waiting.get(t.key())); Item i = new Item(t.key(), label(t, today), false, d); if (d) i.day = today; out.add(i); }
        for (Item i : old) if (!seen.contains(i.id) && ((i.done && i.day.equals(today)) || waiting.containsKey(i.id))) out.add(i);
        return out;
    }
}
