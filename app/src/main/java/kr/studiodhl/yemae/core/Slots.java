package kr.studiodhl.yemae.core;
import java.util.*;

/** 수집 시각: 씨네트래커와 같은 간격(09~23시, 2시간마다 3분). 바꾸려면 HOURS 만 고친다. */
public final class Slots {
    public static final int[] HOURS = {9, 11, 13, 15, 17, 19, 21, 23};
    public static final int MINUTE = 3;
    public static final TimeZone KST = TimeZone.getTimeZone("Asia/Seoul");
    private static long at(long now, int day, int h) {
        Calendar c = Calendar.getInstance(KST); c.setTimeInMillis(now); c.add(Calendar.DATE, day);
        c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, MINUTE); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
    public static long next(long now) {
        for (int d = 0; d < 2; d++) for (int h : HOURS) if (at(now, d, h) > now) return at(now, d, h);
        throw new IllegalStateException();
    }
    public static long last(long now) {
        for (int d = 0; d > -2; d--) for (int i = HOURS.length - 1; i >= 0; i--) if (at(now, d, HOURS[i]) <= now) return at(now, d, HOURS[i]);
        throw new IllegalStateException();
    }
}
