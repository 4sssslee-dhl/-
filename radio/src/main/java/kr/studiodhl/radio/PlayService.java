package kr.studiodhl.radio;
import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import androidx.media3.common.*;
import androidx.media3.datasource.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import kr.studiodhl.radio.core.*;

/** 화면이 꺼지거나 다른 앱으로 가도 계속 들리게 한다. 모든 호출은 화면 쪽 스레드에서만. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class PlayService extends Service {
    static Item now; static String show = ""; static String error; private static ExoPlayer player; private static SharedPreferences spots;
    private final Handler h = new Handler(Looper.getMainLooper()); private final Runnable keep = new Runnable() { @Override public void run() { remember(); h.postDelayed(this, 10000); } };

    static void play(Context c, Item i, String showName) {
        Context app = c.getApplicationContext(); if (spots == null) spots = app.getSharedPreferences("spots", 0);
        if (i.equals(now) && player != null && error == null) { if (!playing()) toggle(); return; }
        remember(); now = i; show = showName; error = null;
        if (player == null) {
            DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setUserAgent(Catalog.AGENT).setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(10000).setReadTimeoutMs(15000);
            player = new ExoPlayer.Builder(app).setMediaSourceFactory(new DefaultMediaSourceFactory(app).setDataSourceFactory(new DefaultDataSource.Factory(app, http))).setWakeMode(C.WAKE_MODE_NETWORK).setHandleAudioBecomingNoisy(true)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true).build();
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build());
            player.addListener(new Player.Listener() {
                @Override public void onPlayerError(PlaybackException e) { Log.w("Radio", "play " + now.url, e); error = e.errorCode >= 2000 && e.errorCode < 2003 ? "연결 안 됨 · 와이파이 확인" : "지금 안 나오는 방송이에요"; }
                @Override public void onPlaybackStateChanged(int s) { if (s == Player.STATE_ENDED && now != null) spots.edit().remove(now.url).apply(); }
            });
        }
        MediaItem.Builder m = new MediaItem.Builder().setUri(i.url); if (i.hls) m.setMimeType(MimeTypes.APPLICATION_M3U8);
        long from = i.kind == Item.Kind.EPISODE ? spots.getLong(i.url, 0) : 0;
        if (from > 0) player.setMediaItem(m.build(), Math.max(0, from - 5000)); else player.setMediaItem(m.build());
        player.prepare(); player.play(); app.startForegroundService(new Intent(app, PlayService.class));
    }
    static void toggle() {
        if (player == null || now == null) return;
        if (error != null || player.getPlaybackState() == Player.STATE_IDLE) { error = null; player.prepare(); player.play(); }
        else if (player.getPlaybackState() == Player.STATE_ENDED) { player.seekTo(0); player.play(); }
        else if (player.getPlayWhenReady()) { player.pause(); remember(); }
        else { if (now.kind == Item.Kind.RADIO) player.seekToDefaultPosition(); player.play(); }
    }
    static void skip(long ms) { if (player == null || error != null) return; long len = length(), to = Math.max(0, player.getCurrentPosition() + ms); player.seekTo(len > 0 ? Math.min(to, len - 1000) : to); }
    static boolean playing() { return player != null && error == null && player.getPlayWhenReady() && player.getPlaybackState() != Player.STATE_ENDED && player.getPlaybackState() != Player.STATE_IDLE; }
    static long position() { return player == null ? 0 : player.getCurrentPosition(); }
    static long length() { long d = player == null || now == null || now.kind == Item.Kind.RADIO ? C.TIME_UNSET : player.getDuration(); return d == C.TIME_UNSET ? 0 : d; }
    static String state() { return error != null ? error : player == null ? "" : player.getPlaybackState() == Player.STATE_BUFFERING ? "연결 중…" : player.getPlaybackState() == Player.STATE_ENDED ? "다 들었어요" : playing() ? "▶ 듣는 중" : "멈춤"; }
    private static void remember() { if (player != null && now != null && now.kind == Item.Kind.EPISODE && error == null && player.getPlaybackState() == Player.STATE_READY && player.getCurrentPosition() > 10000) spots.edit().putLong(now.url, player.getCurrentPosition()).apply(); }

    @Override public int onStartCommand(Intent in, int f, int id) {
        NotificationManager n = getSystemService(NotificationManager.class); n.createNotificationChannel(new NotificationChannel("play", "듣는 중", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "play").setSmallIcon(R.drawable.ic_app).setContentTitle("라디오").setContentText(now == null ? "" : now.title).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
        if (now == null) stopSelf(); h.removeCallbacks(keep); h.postDelayed(keep, 10000); return START_NOT_STICKY;
    }
    /** 멈춘 채로 앱을 나가면 완전히 끈다. */
    static void leave(Context c) { if (playing()) return; remember(); if (player != null) player.release(); player = null; now = null; error = null; c.stopService(new Intent(c, PlayService.class)); }
    @Override public void onDestroy() { h.removeCallbacks(keep); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
