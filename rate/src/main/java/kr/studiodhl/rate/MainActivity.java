package kr.studiodhl.rate;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.IOException;
import kr.studiodhl.rate.core.*;

/** 켜져 있는 동안 15초마다 새로 받는다. 탭하면 바로 받는다. */
public final class MainActivity extends Activity {
    private final Rates rates = new Rates(); private View view; private volatile Thread worker; private long pastAt;
    private final Handler h = new Handler(Looper.getMainLooper()); private final Runnable tick = new Runnable() { @Override public void run() { view.invalidate(); h.postDelayed(this, 1000); } };
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        SharedPreferences p = getPreferences(0); rates.usd = p.getFloat("usd", 0); rates.eur = p.getFloat("eur", 0); rates.at = p.getLong("at", 0);
        view = new View(this) { @Override protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK); float s = Math.min(getWidth() / (float) Face.W, getHeight() / (float) Face.H);
            c.translate((getWidth() - Face.W * s) / 2, (getHeight() - Face.H * s) / 2); c.scale(s, s); Face.draw(new CanvasPen(c), rates, System.currentTimeMillis());
        } };
        setContentView(view);
    }
    @Override protected void onStart() { super.onStart(); Thread t = new Thread(this::loop); worker = t; t.start(); h.post(tick); }
    @Override protected void onStop() { Thread t = worker; worker = null; if (t != null) t.interrupt(); h.removeCallbacks(tick); getPreferences(0).edit().putFloat("usd", (float) rates.usd).putFloat("eur", (float) rates.eur).putLong("at", rates.at).apply(); super.onStop(); }
    private void loop() {
        Thread me = Thread.currentThread();
        while (worker == me) {
            boolean ok = false; try { rates.live(); ok = true; } catch (IOException | RuntimeException ignored) { }
            if (SystemClock.elapsedRealtime() - pastAt > 3600_000 || pastAt == 0) try { rates.history(); pastAt = SystemClock.elapsedRealtime(); } catch (IOException | RuntimeException ignored) { }
            try { Thread.sleep(ok ? 15000 : 5000); } catch (InterruptedException ignored) { }   // 탭하면 깨어나 바로 받는다
        }
    }
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (k != KeyEvent.KEYCODE_ENTER && k != KeyEvent.KEYCODE_DPAD_CENTER) return super.onKeyDown(k, e);
        Thread t = worker; if (e.getRepeatCount() == 0 && t != null) t.interrupt(); return true;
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
