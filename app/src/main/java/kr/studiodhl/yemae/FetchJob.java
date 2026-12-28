package kr.studiodhl.yemae;
import android.app.*;
import android.app.job.*;
import android.content.Intent;
import java.io.IOException;
import java.util.List;
import kr.studiodhl.yemae.core.*;

/** 정해진 시각의 수집. 크게 움직인 영화가 있으면 알림을 띄운다. */
public final class FetchJob extends JobService {
    static final String DONE = "kr.studiodhl.yemae.DONE";
    @Override public boolean onStartJob(JobParameters jp) {
        new Thread(() -> {
            boolean retry = false;
            try {
                List<Snap> all = Store.collect(this); Snap now = all.get(all.size() - 1);
                List<String> al = Snap.alerts(now, Snap.before(all, now), Store.mine(this));
                if (!al.isEmpty()) notifyUser(al);
                sendBroadcast(new Intent(DONE).setPackage(getPackageName()));
            } catch (IOException e) { retry = true; }
            jobFinished(jp, retry);
        }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters jp) { return true; }
    private void notifyUser(List<String> al) {
        NotificationManager m = getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("sharp", "예매율 급변", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        String text = String.join("\n", al);
        m.notify(1, new Notification.Builder(this, "sharp").setSmallIcon(R.drawable.ic_app).setContentTitle("예매율 급변").setContentText(al.get(0))
                .setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build());
    }
}
