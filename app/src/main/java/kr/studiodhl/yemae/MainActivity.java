package kr.studiodhl.yemae;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import java.io.IOException;
import java.util.List;
import kr.studiodhl.yemae.core.*;

public final class MainActivity extends Activity {
    private final Board board = new Board();
    private View view;
    private final BroadcastReceiver done = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { board.snaps = Store.load(c); board.status = ""; view.invalidate(); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new View(this) { @Override protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK);
            float s = Math.min(getWidth() / (float) Board.W, getHeight() / (float) Board.H);
            c.translate((getWidth() - Board.W * s) / 2, (getHeight() - Board.H * s) / 2); c.scale(s, s);
            board.draw(new CanvasPen(c));
        } };
        setContentView(view);
        SlotReceiver.schedule(this);
    }
    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(FetchJob.DONE);
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(done, f, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(done, f);
        board.mine = Store.mine(this); board.snaps = Store.load(this); view.invalidate();
        // 지난 수집 시각 값이 없을 때만 바로 가져온다
        if (board.now() == null || board.now().at < Slots.last(System.currentTimeMillis())) refresh();
    }
    @Override protected void onStop() { unregisterReceiver(done); super.onStop(); }

    private void refresh() {
        if (board.loading) return;
        board.loading = true; board.status = ""; view.invalidate();
        new Thread(() -> {
            List<Snap> got = null; try { got = Store.collect(getApplicationContext()); } catch (IOException | RuntimeException ignored) { }
            final List<Snap> r = got;
            runOnUiThread(() -> { board.loading = false; if (r != null) board.snaps = r; else board.status = "연결 실패"; view.invalidate(); });
        }).start();
    }
    // 안경 터치패드는 키 입력으로 들어온다. 기기 버전에 따라 좌우 또는 상하 키를 쓴다.
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_DPAD_DOWN: board.move(1); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_UP: board.move(-1); break;
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DPAD_CENTER:
                if (e.getRepeatCount() > 0) return true;
                Board.Act a = board.tap();
                if (a == Board.Act.REFRESH) refresh(); else if (a == Board.Act.MINE) Store.mine(this, board.mine);
                break;
            default: return super.onKeyDown(k, e);
        }
        view.invalidate(); return true;
    }
    @Override public void onBackPressed() { if (board.back()) view.invalidate(); else super.onBackPressed(); }

    private static final class CanvasPen implements Pen {
        private static final int[] G = {0xFF00A045, 0xFF00D05A, 0xFF00FF66};
        private final Canvas c; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        CanvasPen(Canvas c) { this.c = c; }
        private void font(float size, boolean b) { p.setTextSize(size); p.setTypeface(b ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); p.setStyle(Paint.Style.FILL); }
        private void color(int l) { p.setColor(l < 0 ? Color.BLACK : G[l]); }
        @Override public float width(String s, float size, boolean b) { font(size, b); return p.measureText(s); }
        @Override public void text(String s, float x, float y, float size, boolean b, int al, int l) { float w = width(s, size, b); color(l); c.drawText(s, al == LEFT ? x : al == RIGHT ? x - w : x - w / 2, y, p); }
        @Override public void box(float x, float y, float w, float h, boolean f, int l) { color(l); p.setStyle(f ? Paint.Style.FILL : Paint.Style.STROKE); p.setStrokeWidth(3); c.drawRoundRect(x, y, x + w, y + h, f && w < 20 ? 0 : 10, f && w < 20 ? 0 : 10, p); }
        @Override public void line(float a, float b, float x, float y, float t, int l) { color(l); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(t); c.drawLine(a, b, x, y, p); }
    }
}
