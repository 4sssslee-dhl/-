package kr.studiodhl.nav.phone;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.location.*;
import android.os.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import kr.studiodhl.nav.core.*;

/** 위치를 따라가며 안내를 만들고, 연결된 안경에 1초마다 보낸다. 화면이 꺼져도 계속 돈다. */
public final class NavService extends Service implements LocationListener {
    static volatile Hud hud = new Hud(); static volatile boolean running, linked;
    static volatile Tmap.Place target; static volatile String key = ""; static volatile Location last;
    private volatile boolean alive; private volatile Guider guide; private Tmap.Place guiding; private boolean routing; private long retryAt;
    private BluetoothServerSocket server; private final List<BluetoothSocket> socks = Collections.synchronizedList(new ArrayList<>());
    private LocationManager lm; private PowerManager.WakeLock lock;

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (!alive) {
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("nav", "길안내", NotificationManager.IMPORTANCE_LOW));
            Notification n = new Notification.Builder(this, "nav").setSmallIcon(R.drawable.ic_app).setContentTitle("안경 길안내 켜짐")
                    .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).setOngoing(true).build();
            try {
                if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION); else startForeground(1, n);
                lm = getSystemService(LocationManager.class);
                for (String p : new String[]{LocationManager.GPS_PROVIDER, "fused"}) if (lm.getAllProviders().contains(p)) lm.requestLocationUpdates(p, 1000, 0, this, Looper.getMainLooper());
            } catch (SecurityException e) { stopSelf(); return START_NOT_STICKY; }
            alive = running = true; hud = new Hud(); hud.msg = "위치를 찾는 중";
            lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nav:walk"); lock.acquire(4 * 3600_000L);
            new Thread(this::accept).start(); new Thread(this::send).start();
        }
        if (last != null && System.currentTimeMillis() - last.getTime() < 15000) step(last);
        return START_NOT_STICKY;
    }
    @Override public void onDestroy() {
        alive = running = linked = false; target = null; hud = new Hud();
        if (lm != null) lm.removeUpdates(this); if (lock != null && lock.isHeld()) lock.release();
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        synchronized (socks) { for (BluetoothSocket s : socks) close(s); }
        super.onDestroy();
    }
    private static void close(BluetoothSocket s) { try { s.close(); } catch (IOException ignored) { } }

    @Override public void onLocationChanged(Location l) {
        // GPS가 잡히면 부정확한 값은 버린다
        if (l.hasAccuracy() && l.getAccuracy() > 60) return;
        if (last != null && l.getTime() - last.getTime() < 4000 && l.getAccuracy() > last.getAccuracy() * 2 + 10) return;
        last = l; step(l);
    }
    @Override public void onProviderDisabled(String p) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onStatusChanged(String p, int s, Bundle b) { }

    private void step(Location l) {
        Tmap.Place t = target;
        if (t == null) { Hud h = new Hud(); hud = h; return; }
        if (guide == null || guiding != t) { route(l, t); return; }
        Hud h = guide.update(l.getLatitude(), l.getLongitude(), l.hasAccuracy() ? l.getAccuracy() : 20); hud = h;
        if (h.state.equals("OFF")) route(l, t);
    }
    private void route(Location l, Tmap.Place t) {
        long now = SystemClock.elapsedRealtime(); if (routing || (guiding == t && now < retryAt)) return;
        routing = true; guiding = t; retryAt = now + 15000;      // 무료 사용량을 아끼려고 다시 찾기는 15초 간격
        if (!hud.state.equals("OFF")) { Hud h = new Hud(); h.msg = "경로를 찾는 중"; hud = h; guide = null; }
        new Thread(() -> {
            Route r = null; String err = "";
            try { r = Tmap.walk(key, l.getLatitude(), l.getLongitude(), t); } catch (IOException | RuntimeException e) { err = e instanceof java.net.UnknownHostException ? "인터넷 연결을 확인하세요" : String.valueOf(e.getMessage()); }
            final Route got = r; final String msg = err;
            new Handler(Looper.getMainLooper()).post(() -> {
                routing = false; if (!alive || target != t) return;
                if (got != null) { guide = new Guider(got, t.name); step(last); } else { Hud h = new Hud(); h.msg = msg; hud = h; guide = null; }
            });
        }).start();
    }
    private void accept() {
        while (alive) {
            try {
                BluetoothAdapter a = getSystemService(BluetoothManager.class).getAdapter();
                server = a.listenUsingInsecureRfcommWithServiceRecord("glass-nav", Hud.ID);
                while (alive) { BluetoothSocket s = server.accept(); socks.add(s); }
            } catch (IOException | RuntimeException e) { SystemClock.sleep(3000); }
        }
    }
    private void send() {
        while (alive) {
            byte[] b = hud.line().getBytes(StandardCharsets.UTF_8);
            for (BluetoothSocket s : new ArrayList<>(socks)) try { s.getOutputStream().write(b); } catch (IOException e) { close(s); socks.remove(s); }
            linked = !socks.isEmpty(); SystemClock.sleep(1000);
        }
    }
}
