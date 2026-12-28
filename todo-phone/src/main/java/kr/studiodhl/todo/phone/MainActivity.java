package kr.studiodhl.todo.phone;
import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import kr.studiodhl.todo.core.Item;

public final class MainActivity extends Activity {
    private EditText word; private TextView link; private LinearLayout list; private CheckBox cal; private int shown;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() { @Override public void run() { show(); h.postDelayed(this, 1000); } };
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private TextView label(String s, int size, boolean bold) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(0xFF111111); if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, dp(6), 0, dp(6)); return t; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.WHITE);
        root.setOnApplyWindowInsetsListener((v, i) -> { v.setPadding(dp(18), i.getSystemWindowInsetTop() + dp(10), dp(18), Math.max(i.getSystemWindowInsetBottom(), dp(12))); return i; });
        root.addView(label("안경 할 일", 24, true)); link = label("", 15, false); root.addView(link);
        LinearLayout row = new LinearLayout(this);
        word = new EditText(this); word.setHint("할 일 적기"); word.setSingleLine(); word.setImeOptions(EditorInfo.IME_ACTION_DONE); word.setOnEditorActionListener((v, a, e) -> { add(); return true; });
        Button plus = new Button(this); plus.setText("추가"); plus.setTextSize(17); plus.setOnClickListener(v -> add());
        row.addView(word, new LinearLayout.LayoutParams(0, -2, 1)); row.addView(plus); root.addView(row);
        cal = new CheckBox(this); cal.setText("휴대폰 캘린더의 오늘 일정도 보이기"); cal.setTextSize(16); cal.setTextColor(0xFF111111); cal.setMinHeight(dp(48)); cal.setChecked(Store.calendar(this));
        cal.setOnClickListener(v -> { Store.calendar(this, cal.isChecked()); if (cal.isChecked() && !Store.calendar(this)) requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 2); });
        root.addView(cal);
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); ScrollView sc = new ScrollView(this); sc.addView(list); root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(label("완료한 일은 다음 날 자동으로 사라집니다", 13, false));
        setContentView(root); shared(getIntent());
        List<String> need = new ArrayList<>(); if (Build.VERSION.SDK_INT >= 31) need.add(Manifest.permission.BLUETOOTH_CONNECT); if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS);
        if (ready()) start(); else requestPermissions(need.toArray(new String[0]), 1);
    }
    private boolean ready() { return Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED; }
    private void start() { startForegroundService(new Intent(this, LinkService.class)); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (c == 1 && ready()) start(); if (c == 2) { cal.setChecked(Store.calendar(this)); Store.version++; } }
    /** 카톡 등에서 '공유'로 보낸 글은 입력칸에 넣어 확인하고 추가하게 한다. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); shared(i); }
    private void shared(Intent i) { if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return; CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT); if (t != null) { word.setText(t.toString().replaceAll("\\s+", " ").trim()); word.setSelection(word.length()); } i.setAction(Intent.ACTION_MAIN); }
    @Override protected void onResume() { super.onResume(); shown = 0; h.post(tick); if (ready()) start(); }
    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }
    private void add() { String t = word.getText().toString().trim(); if (t.isEmpty()) return; Store.add(this, t); word.setText(""); show(); }

    private void show() {
        link.setText(!ready() ? "근처 기기(블루투스) 권한을 허용해야 안경에 보입니다" : LinkService.linked ? "안경 연결됨" : "안경에서 '할 일' 앱을 열면 연결됩니다");
        if (shown == Store.version) return; List<Item> l = Store.all(this); shown = Store.version; list.removeAllViews();
        for (int pass = 0; pass < 3; pass++) for (Item i : l) if ((i.event ? 0 : i.done ? 2 : 1) == pass) list.addView(row(i));
        if (l.isEmpty()) list.addView(label("아직 적은 할 일이 없습니다", 17, false));
    }
    private View row(Item i) {
        if (i.event) return label("일정  " + i.text, 18, false);
        LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL);
        CheckBox c = new CheckBox(this); c.setText(i.text); c.setTextSize(18); c.setMinHeight(dp(52)); c.setChecked(i.done); c.setTextColor(i.done ? 0xFF767676 : 0xFF111111); if (i.done) c.setPaintFlags(c.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        c.setOnClickListener(v -> { Store.mark(this, i.id, c.isChecked()); show(); });
        Button x = new Button(this); x.setText("삭제"); x.setOnClickListener(v -> { Store.remove(this, i.id); show(); });
        r.addView(c, new LinearLayout.LayoutParams(0, -2, 1)); r.addView(x); return r;
    }
}
