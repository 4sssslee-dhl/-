package kr.studiodhl.radio;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.*;
import android.util.Log;
import android.view.*;
import java.io.IOException;
import java.util.*;
import kr.studiodhl.radio.core.*;

/** 밀기: 옮기기, 탭: 고르기, 두 번 탭: 뒤로. */
public final class MainActivity extends Activity {
    private static final String VOICE = "말로 찾기", RADIO = "라디오", CHART = "인기 팟캐스트", FILM = "영화 팟캐스트", NOW = "지금 듣는 방송";
    private interface Load { List<Item> get() throws IOException; }
    private static final class Page { String head, show; List<Item> rows = new ArrayList<>(); int at; String note; Load load; boolean home; }
    private final ArrayDeque<Page> pages = new ArrayDeque<>(); private boolean playerOn; private View view; private SharedPreferences prefs; private long moved;
    private List<Item> stations = new ArrayList<>();
    private final Handler h = new Handler(Looper.getMainLooper()); private final Runnable tick = new Runnable() { @Override public void run() { view.invalidate(); h.postDelayed(this, 500); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); prefs = getSharedPreferences("recent", 0);
        view = new View(this) { @Override protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK); float s = Math.min(getWidth() / (float) Face.W, getHeight() / (float) Face.H); c.translate((getWidth() - Face.W * s) / 2, (getHeight() - Face.H * s) / 2); c.scale(s, s); Pen p = new CanvasPen(c);
            if (playerOn && PlayService.now != null) Face.player(p, PlayService.now, PlayService.show, PlayService.state(), PlayService.playing(), PlayService.position(), PlayService.length());
            else { Page g = pages.peek(); Face.list(p, g.head, g.rows, g.at, g.note, PlayService.now == null ? -1 : g.rows.indexOf(PlayService.now)); }
        } };
        setContentView(view); Page home = new Page(); home.head = "라디오 · 팟캐스트"; home.home = true; pages.push(home); home(); playerOn = PlayService.playing();
    }
    @Override protected void onStart() { super.onStart(); h.post(tick); }
    @Override protected void onStop() { h.removeCallbacks(tick); super.onStop(); }
    @Override protected void onDestroy() { if (isFinishing()) PlayService.leave(this); super.onDestroy(); }

    private void home() {
        Page g = pages.peekLast(); List<Item> r = new ArrayList<>(); if (PlayService.now != null) r.add(Item.menu(NOW, PlayService.now.title));
        r.addAll(recent()); r.add(Item.menu(VOICE, "방송 이름을 말하면 찾아요")); r.add(Item.menu(RADIO, "")); r.add(Item.menu(CHART, "")); r.add(Item.menu(FILM, "")); g.rows = r; g.at = Math.min(g.at, r.size() - 1);
    }
    /** 자주 들은 순서로 다섯 개 */
    private List<Item> recent() {
        List<String[]> l = new ArrayList<>(); for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) { String[] p = e.getValue().toString().split("\t", 3); if (p.length == 3) l.add(p); }
        l.sort((a, b) -> { int k = Integer.compare(Integer.parseInt(b[0]), Integer.parseInt(a[0])); return k != 0 ? k : Long.compare(Long.parseLong(b[1]), Long.parseLong(a[1])); });
        List<Item> out = new ArrayList<>(); for (String[] p : l) if (out.size() < 5) out.add(Item.load(p[2])); return out;
    }
    private void count(Item i) { String old = prefs.getString(i.url, "0\t"); prefs.edit().putString(i.url, Integer.parseInt(old.substring(0, old.indexOf('\t'))) + 1 + "\t" + System.currentTimeMillis() + "\t" + i.save()).apply(); }

    private void open(String head, String show, Load load) { Page g = new Page(); g.head = head; g.show = show; g.load = load; pages.push(g); load(g); }
    private void load(Page g) {
        g.note = "가져오는 중"; view.invalidate();
        new Thread(() -> {
            List<Item> r = null; String note = null;
            try { r = g.load.get(); if (r.isEmpty()) note = "찾은 방송이 없어요\n두 번 탭하면 돌아가요"; } catch (IOException | RuntimeException e) { Log.w("Radio", "load", e); note = "가져오지 못했어요\n와이파이를 확인하고 탭하세요"; }
            List<Item> rows = r; String n = note;
            runOnUiThread(() -> { Log.i("Radio", g.head + ": " + (n != null ? n : rows.size() + "개, 첫 줄 " + rows.get(0).title)); g.note = n; if (rows != null) { g.rows = rows; g.at = 0; if (RADIO.equals(g.head)) stations = rows; } view.invalidate(); });
        }).start();
    }
    private void select() {
        Page g = pages.peek(); if (g.note != null) { if (g.load != null && g.rows.isEmpty() && !g.note.startsWith("가져오는")) load(g); return; }
        if (g.rows.isEmpty()) return; Item i = g.rows.get(g.at);
        switch (i.kind) {
            case RADIO: count(i); PlayService.play(this, i, "라디오"); playerOn = true; break;
            case SHOW: open(i.title, i.title, () -> Catalog.episodes(i)); shown = i; break;
            case EPISODE: if (shown != null) count(shown); PlayService.play(this, i, g.show); playerOn = true; break;
            default:
                if (i.title.equals(NOW)) playerOn = true;
                else if (i.title.equals(VOICE)) VoiceSearch.show(this, q -> open(q, null, () -> Catalog.search(q)), null);
                else if (i.title.equals(RADIO)) open(RADIO, null, Catalog::radio);
                else if (i.title.equals(CHART)) open(CHART, null, Catalog::chart);
                else open(FILM, null, () -> Catalog.podcasts("영화"));
        }
    }
    private Item shown;
    private void move(int d) {
        long t = SystemClock.elapsedRealtime(); if (t - moved < 200) return; moved = t;
        if (!playerOn) { Page g = pages.peek(); if (g.note == null && !g.rows.isEmpty()) g.at = Math.floorMod(g.at + d, g.rows.size()); return; }
        if (PlayService.now.kind != Item.Kind.RADIO) { PlayService.skip(d * 30000L); return; }
        List<Item> l = stations; if (l.isEmpty()) { new Thread(() -> { try { List<Item> r = Catalog.radio(); runOnUiThread(() -> { stations = r; moved = 0; if (playerOn && PlayService.now != null) move(d); }); } catch (IOException e) { Log.w("Radio", "list", e); } }).start(); return; }
        int k = l.indexOf(PlayService.now); PlayService.play(this, l.get(Math.floorMod(k < 0 ? 0 : k + d, l.size())), "라디오");
        for (Page g : pages) { int n = g.rows.indexOf(PlayService.now); if (RADIO.equals(g.head) && n >= 0) g.at = n; }
    }
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_DPAD_DOWN: if (e.getRepeatCount() == 0) move(1); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_UP: if (e.getRepeatCount() == 0) move(-1); break;
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DPAD_CENTER: if (e.getRepeatCount() == 0) { if (playerOn && PlayService.now != null) PlayService.toggle(); else { playerOn = false; select(); } } break;
            default: return super.onKeyDown(k, e);
        }
        view.invalidate(); return true;
    }
    @Override public void onBackPressed() {
        if (playerOn) { playerOn = false; if (pages.peek().home) { pages.peek().at = 0; home(); } }
        else if (pages.size() > 1) { pages.pop(); if (pages.peek().home) { pages.peek().at = 0; home(); } }
        else if (PlayService.playing()) { moveTaskToBack(true); return; } else { super.onBackPressed(); return; }
        view.invalidate();
    }
    private static final class CanvasPen implements Pen {
        private static final int[] L = {0xFF00A045, 0xFF00D05A, 0xFF00FF66, 0xFF007A38}; private final Canvas c; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        CanvasPen(Canvas c) { this.c = c; p.setStrokeCap(Paint.Cap.ROUND); }
        @Override public float width(String s, float z, boolean b) { p.setTextSize(z); p.setTypeface(b ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); return p.measureText(s); }
        @Override public void text(String s, float x, float y, float z, boolean b, int a, int l) { float w = width(s, z, b); p.setStyle(Paint.Style.FILL); p.setColor(L[l]); c.drawText(s, a == LEFT ? x : a == RIGHT ? x - w : x - w / 2, y, p); }
        @Override public void clear(float x, float y, float w, float h) { p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK); c.drawRect(x, y, x + w, y + h, p); }
        @Override public void line(float a, float b, float x, float y, float t, int l) { p.setStyle(Paint.Style.STROKE); p.setColor(L[l]); p.setStrokeWidth(t); c.drawLine(a, b, x, y, p); }
    }
}
