package kr.studiodhl.radio.core;
import java.util.*;
/** 작은 JSON 읽기. 객체는 Map, 배열은 List, 숫자는 Double. */
public final class Json {
    private final String s; private int i;
    private Json(String s) { this.s = s; }
    public static Object parse(String s) { try { Json j = new Json(s); return j.value(); } catch (StringIndexOutOfBoundsException | NumberFormatException e) { throw new IllegalArgumentException("응답 형식 오류"); } }
    private char ws() { while (Character.isWhitespace(s.charAt(i))) i++; return s.charAt(i); }
    private Object value() {
        char c = ws();
        if (c == '{') { Map<String, Object> m = new LinkedHashMap<>(); i++; if (ws() == '}') { i++; return m; }
            while (true) { ws(); String k = str(); if (ws() != ':') throw new IllegalArgumentException("응답 형식 오류"); i++; m.put(k, value()); if (ws() == ',') { i++; continue; } i++; return m; } }
        if (c == '[') { List<Object> l = new ArrayList<>(); i++; if (ws() == ']') { i++; return l; }
            while (true) { l.add(value()); if (ws() == ',') { i++; continue; } i++; return l; } }
        if (c == '"') return str();
        int b = i; while (i < s.length() && ",]} \r\n\t".indexOf(s.charAt(i)) < 0) i++;
        String t = s.substring(b, i);
        return t.equals("null") ? null : t.equals("true") ? Boolean.TRUE : t.equals("false") ? Boolean.FALSE : (Object) Double.valueOf(t);
    }
    private String str() {
        if (s.charAt(i++) != '"') throw new IllegalArgumentException("응답 형식 오류");
        StringBuilder b = new StringBuilder();
        for (char c; (c = s.charAt(i++)) != '"'; ) {
            if (c != '\\') { b.append(c); continue; }
            c = s.charAt(i++);
            if (c == 'u') { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; }
            else b.append(c == 'n' ? '\n' : c == 't' ? '\t' : c == 'r' ? '\r' : c == 'b' || c == 'f' ? ' ' : c);
        }
        return b.toString();
    }
    @SuppressWarnings("unchecked") public static Map<String, Object> map(Object o) { return o instanceof Map ? (Map<String, Object>) o : Collections.emptyMap(); }
    @SuppressWarnings("unchecked") public static List<Object> list(Object o) { return o instanceof List ? (List<Object>) o : Collections.emptyList(); }
    public static String str(Object o) { return o == null ? "" : o instanceof Double && (Double) o == Math.rint((Double) o) ? String.valueOf(((Double) o).longValue()) : o.toString(); }
    public static double num(Object o, double d) { try { return o == null ? d : Double.parseDouble(o.toString()); } catch (NumberFormatException e) { return d; } }
}
