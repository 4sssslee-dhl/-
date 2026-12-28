package kr.studiodhl.todo.phone;
import android.app.*;
import android.bluetooth.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import kr.studiodhl.todo.core.Item;

/** 안경의 접속을 기다렸다가 목록을 보내고, 안경에서 누른 체크를 받는다. */
public final class LinkService extends Service {
    static volatile boolean linked;
    private volatile boolean alive; private BluetoothServerSocket server; private final List<BluetoothSocket> socks = new CopyOnWriteArrayList<>();
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (alive) return START_STICKY;
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("link", "안경 연결", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "link").setSmallIcon(R.drawable.ic_app).setContentTitle("안경에 할 일 보내는 중")
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).setOngoing(true).build();
        try { if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE); else startForeground(1, n); }
        catch (RuntimeException e) { stopSelf(); return START_NOT_STICKY; }
        alive = true; new Thread(this::accept).start(); new Thread(this::send).start(); new Thread(() -> { while (alive) { Ms.tick(this, !socks.isEmpty() || Ms.uiOpen); SystemClock.sleep(1000); } }).start(); return START_STICKY;
    }
    @Override public void onDestroy() { alive = linked = false; try { if (server != null) server.close(); } catch (IOException ignored) { } for (BluetoothSocket s : socks) drop(s); super.onDestroy(); }
    private void drop(BluetoothSocket s) { socks.remove(s); try { s.close(); } catch (IOException ignored) { } }
    private void write(BluetoothSocket s, String l) throws IOException { synchronized (s) { s.getOutputStream().write(l.getBytes(StandardCharsets.UTF_8)); } }
    private void accept() {
        while (alive) try {
            server = getSystemService(BluetoothManager.class).getAdapter().listenUsingInsecureRfcommWithServiceRecord("glass-todo", Item.ID);
            while (alive) { BluetoothSocket s = server.accept(); socks.add(s); Ms.soon(); new Thread(() -> read(s)).start(); }
        } catch (IOException | RuntimeException e) { SystemClock.sleep(3000); }
    }
    private void read(BluetoothSocket s) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            for (String l; (l = r.readLine()) != null; ) { long[] m = Item.marked('D', l); if (m == null) continue; Store.mark(this, m[0], m[1] == 1); write(s, Item.mark('A', m[0], m[1] == 1)); }
        } catch (IOException ignored) { }
        drop(s);
    }
    /** 바뀌면 바로, 아니면 4초마다 보낸다. 일정은 1분마다 다시 읽는다. */
    private void send() {
        int sent = 0, tick = 0; String line = "";
        while (alive) {
            if (!socks.isEmpty() && (Store.version != sent || tick % 8 == 0)) {
                if (Store.version != sent || line.isEmpty() || tick % 120 == 0) { sent = Store.version; line = Item.pack(Store.all(this)); }
                for (BluetoothSocket s : socks) try { write(s, line); } catch (IOException e) { drop(s); }
            }
            linked = !socks.isEmpty(); tick++; SystemClock.sleep(500);
        }
    }
}
