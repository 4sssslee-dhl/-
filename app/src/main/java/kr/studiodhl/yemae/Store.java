package kr.studiodhl.yemae;
import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import kr.studiodhl.yemae.core.*;

/** 수집 기록(최근 100회)과 내 영화. 안경 안에만 저장한다. */
final class Store {
    private static final int KEEP = 100;
    static synchronized List<Snap> load(Context c) {
        File f = new File(c.getFilesDir(), "snaps.tsv"); if (!f.exists()) return new ArrayList<>();
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return Snap.load(new String(o.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException e) { return new ArrayList<>(); }
    }
    /** 네트워크를 쓰므로 화면 스레드에서 부르지 않는다. */
    static synchronized List<Snap> collect(Context c) throws IOException {
        List<Row> rows = Kobis.fetch(); List<Snap> all = load(c);
        all.add(new Snap(System.currentTimeMillis(), rows));
        while (all.size() > KEEP) all.remove(0);
        File tmp = new File(c.getFilesDir(), "snaps.tmp");
        try (OutputStream o = new FileOutputStream(tmp)) { o.write(Snap.save(all).getBytes(StandardCharsets.UTF_8)); }
        if (!tmp.renameTo(new File(c.getFilesDir(), "snaps.tsv"))) throw new IOException("저장 실패");
        return all;
    }
    static String mine(Context c) { return c.getSharedPreferences("set", 0).getString("mine", Row.norm("듄: 파트 3")); }
    static void mine(Context c, String k) { c.getSharedPreferences("set", 0).edit().putString("mine", k).apply(); }
}
