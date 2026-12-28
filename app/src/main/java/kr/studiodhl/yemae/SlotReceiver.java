package kr.studiodhl.yemae;
import android.app.*;
import android.app.job.*;
import android.content.*;
import kr.studiodhl.yemae.core.Slots;

/** 수집 시각이 되면 수집 작업을 걸고 다음 시각을 예약한다. */
public final class SlotReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        schedule(c);
        if ("slot".equals(i.getAction()))
            c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(1, new ComponentName(c, FetchJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }
    static void schedule(Context c) {
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, SlotReceiver.class).setAction("slot"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Slots.next(System.currentTimeMillis()), p);
    }
}
