package kr.studiodhl.todo.glass;
import android.app.Activity;
import android.bluetooth.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import kr.studiodhl.todo.core.*;

/** 휴대폰에서 목록을 받아 보여준다. 연결이 끊겨도 마지막 목록과 체크는 남는다. 목록은 화면 스레드에서만 바꾼다. */
public final class MainActivity extends Activity {
    private final Board board = new Board(); private View view; private boolean linked; private long heard;
    private volatile Thread worker; private volatile BluetoothSocket sock; private final ExecutorService out = Executors.newSingleThreadExecutor(); private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable watch = new Runnable() { @Override public void run() { if (linked && SystemClock.elapsedRealtime() - heard > 12000) { linked = false; drop(); } view.invalidate(); h.postDelayed(this, 3000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        for (Item i : Item.load(getPreferences(0).getString("pending", ""))) board.pending.put(i.id, i.done);
        board.set(Item.load(getPreferences(0).getString("items", "")));
        view = new View(this) { @Override protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK); float s = Math.min(getWidth() / (float) Board.W, getHeight() / (float) Board.H);
            c.translate((getWidth() - Board.W * s) / 2, (getHeight() - Board.H * s) / 2); c.scale(s, s); board.draw(new CanvasPen(c), new SimpleDateFormat("M월 d일 (E) HH:mm", Locale.KOREA).format(new Date()), linked);
        } };
        setContentView(view);
    }
    @Override protected void onStart() { super.onStart(); Thread t = new Thread(this::loop); worker = t; t.start(); h.post(watch); }
    @Override protected void onStop() { worker = null; drop(); linked = false; h.removeCallbacks(watch); super.onStop(); }
    @Override protected void onDestroy() { out.shutdown(); super.onDestroy(); }
    private void drop() { BluetoothSocket s = sock; if (s != null) try { s.close(); } catch (IOException ignored) { } }
    private void save() { List<Item> p = new ArrayList<>(); for (Map.Entry<Long, Boolean> e : board.pending.entrySet()) p.add(new Item(e.getKey(), "-", false, e.getValue())); getPreferences(0).edit().putString("items", Item.save(board.items())).putString("pending", Item.save(p)).apply(); }
    private void flush() {
        BluetoothSocket s = sock; if (s == null || out.isShutdown() || board.pending.isEmpty()) return; StringBuilder b = new StringBuilder(); for (Map.Entry<Long, Boolean> e : board.pending.entrySet()) b.append(Item.mark('D', e.getKey(), e.getValue()));
        out.execute(() -> { try { s.getOutputStream().write(b.toString().getBytes(StandardCharsets.UTF_8)); } catch (IOException ignored) { } });
    }
    private void got(String l) {
        List<Item> n = Item.unpack(l); long[] a = Item.marked('A', l); heard = SystemClock.elapsedRealtime(); linked = true;
        if (a != null) { Boolean d = board.pending.get(a[0]); if (d != null && d == (a[1] == 1)) board.pending.remove(a[0]); }
        if (n != null) { board.set(n); flush(); }
        save(); view.invalidate();
    }
    private void loop() {
        Thread me = Thread.currentThread();
        while (worker == me) {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a != null && a.isEnabled()) for (BluetoothDevice d : a.getBondedDevices()) {
                if (worker != me) return;
                try (BluetoothSocket s = d.createInsecureRfcommSocketToServiceRecord(Item.ID)) {
                    sock = s; s.connect(); if (worker != me) return;
                    BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                    for (String l; worker == me && (l = r.readLine()) != null; ) { final String x = l; h.post(() -> { if (worker == me) got(x); }); }
                } catch (IOException | RuntimeException ignored) { }
                h.post(() -> { linked = false; view.invalidate(); });
            }
            SystemClock.sleep(2000);
        }
    }
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_DPAD_DOWN: board.move(1); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_UP: board.move(-1); break;
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DPAD_CENTER: if (e.getRepeatCount() == 0 && board.tap() != null) { save(); flush(); } break;
            default: return super.onKeyDown(k, e);
        }
        view.invalidate(); return true;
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
