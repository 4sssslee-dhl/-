package kr.studiodhl.rate;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.IOException;
import kr.studiodhl.rate.core.*;

/** 켜져 있는 동안 15초마다 새로 받는다. 탭: 한 달 흐름 보기, 밀기: 글씨 크기. */
public final class MainActivity extends Activity {
    private final Rates rates = new Rates(); private View view; private volatile Thread worker; private long pastAt; private int size; private boolean chart;
    private final Handler h = new Handler(Looper.getMainLooper()); private final Runnable tick = new Runnable() { @Override public void run() { view.invalidate(); h.postDelayed(this, 1000); } };
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        SharedPreferences p = getPreferences(0); rates.usd = p.getFloat("usd", 0); rates.eur = p.getFloat("eur", 0); rates.at = p.getLong("at", 0); size = Math.max(0, Math.min(2, p.getInt("size", 1)));
        view = new View(this) { @Override protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK); float s = Math.min(getWidth() / (float) Face.W, getHeight() / (float) Face.H);
            c.translate((getWidth() - Face.W * s) / 2, (getHeight() - Face.H * s) / 2); c.scale(s, s); Face.draw(new CanvasPen(c), rates, System.currentTimeMillis(), size, chart);
        } };
        setContentView(view);
    }
    @Override protected void onStart() { super.onStart(); Thread t = new Thread(this::loop); worker = t; t.start(); h.post(tick); }
    @Override protected void onStop() { Thread t = worker; worker = null; if (t != null) t.interrupt(); h.removeCallbacks(tick); getPreferences(0).edit().putFloat("usd", (float) rates.usd).putFloat("eur", (float) rates.eur).putLong("at", rates.at).putInt("size", size).apply(); super.onStop(); }
    private void loop() {
        Thread me = Thread.currentThread();
        while (worker == me) {
            boolean ok = false; try { rates.live(); ok = true; } catch (IOException | RuntimeException ignored) { }
            if (SystemClock.elapsedRealtime() - pastAt > 3600_000 || pastAt == 0) try { rates.history(); pastAt = SystemClock.elapsedRealtime(); } catch (IOException | RuntimeException ignored) { }
            try { Thread.sleep(ok ? 15000 : 5000); } catch (InterruptedException ignored) { }
        }
    }
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_DPAD_DOWN: size = Math.min(2, size + 1); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_UP: size = Math.max(0, size - 1); break;
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DPAD_CENTER: if (e.getRepeatCount() == 0) chart = !chart; break;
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
