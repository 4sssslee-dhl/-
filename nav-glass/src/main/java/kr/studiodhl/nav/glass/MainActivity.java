package kr.studiodhl.nav.glass;
import android.app.Activity;
import android.bluetooth.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import kr.studiodhl.nav.core.*;

/** 페어링된 휴대폰에 접속해 안내를 받아 그린다. */
public final class MainActivity extends Activity {
    private volatile Hud hud; private volatile String map; private boolean showMap = true; private volatile String link = "휴대폰 연결 중"; private volatile long heard; private volatile Thread worker; private volatile BluetoothSocket sock; private View view;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable watch = new Runnable() { @Override public void run() { if (link == null && SystemClock.elapsedRealtime() - heard > 6000) { link = "휴대폰 신호 없음"; drop(); view.invalidate(); } h.postDelayed(this, 1000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new View(this) { @Override protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK); float s = Math.min(getWidth() / (float) Face.W, getHeight() / (float) Face.H);
            c.translate((getWidth() - Face.W * s) / 2, (getHeight() - Face.H * s) / 2); c.scale(s, s); Face.draw(new CanvasPen(c), hud, link, showMap ? map : null);
        } };
        setContentView(view); showMap = getPreferences(0).getBoolean("map", true);
    }
    /** 탭: 약도 켜기·끄기 */
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (k != KeyEvent.KEYCODE_ENTER && k != KeyEvent.KEYCODE_DPAD_CENTER) return super.onKeyDown(k, e);
        if (e.getRepeatCount() == 0) { showMap = !showMap; getPreferences(0).edit().putBoolean("map", showMap).apply(); view.invalidate(); }
        return true;
    }
    @Override protected void onStart() { super.onStart(); Thread t = new Thread(this::loop); worker = t; t.start(); h.post(watch); }
    @Override protected void onStop() { worker = null; drop(); h.removeCallbacks(watch); super.onStop(); }
    private void drop() { BluetoothSocket s = sock; if (s != null) try { s.close(); } catch (IOException ignored) { } }
    private void say(String s) { link = s; view.postInvalidate(); }

    private void loop() {
        Thread me = Thread.currentThread();
        while (worker == me) {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null || !a.isEnabled()) say("블루투스가 꺼져 있습니다");
            else if (a.getBondedDevices().isEmpty()) say("연결된 휴대폰이 없습니다");
            else for (BluetoothDevice d : a.getBondedDevices()) {
                if (worker != me) return;
                try (BluetoothSocket s = d.createInsecureRfcommSocketToServiceRecord(Hud.ID)) {
                    sock = s; s.connect(); if (worker != me) return;
                    BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                    for (String l; worker == me && (l = r.readLine()) != null; ) { if (l.startsWith("M")) { map = l.startsWith("M1") ? l : null; continue; } Hud n = Hud.read(l); if (n == null) continue; hud = n; heard = SystemClock.elapsedRealtime(); say(null); }
                } catch (IOException | RuntimeException ignored) { }
                if (worker == me) say("휴대폰 연결 중");
            }
            SystemClock.sleep(2000);
        }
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
