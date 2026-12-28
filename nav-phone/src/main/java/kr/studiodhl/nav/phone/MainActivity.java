package kr.studiodhl.nav.phone;
import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import kr.studiodhl.nav.core.*;

public final class MainActivity extends Activity {
    private LinearLayout keyBox, mainBox; private EditText keyEdit, word; private TextView info, link; private Button stop; private ListView list;
    private final List<Tmap.Place> found = new ArrayList<>(); private Tmap.Place pending;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() { @Override public void run() { show(); h.postDelayed(this, 1000); } };

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private TextView label(String s, int size, boolean bold) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(0xFF111111); if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, dp(6), 0, dp(6)); return t; }
    private Button button(String s, View.OnClickListener c) { Button b = new Button(this); b.setText(s); b.setTextSize(17); b.setOnClickListener(c); return b; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.WHITE);
        root.setOnApplyWindowInsetsListener((v, i) -> { int k = Math.max(i.getSystemWindowInsetBottom(), dp(12)); v.setPadding(dp(18), i.getSystemWindowInsetTop() + dp(10), dp(18), k); return i; });
        root.addView(label("안경 길안내", 24, true));
        SharedPreferences sp = getSharedPreferences("set", 0); NavService.key = sp.getString("key", "");

        keyBox = new LinearLayout(this); keyBox.setOrientation(LinearLayout.VERTICAL);
        keyBox.addView(label("티맵 앱키를 넣어주세요. 이 휴대폰에만 저장됩니다.", 16, false));
        keyEdit = new EditText(this); keyEdit.setHint("앱키 붙여넣기"); keyEdit.setSingleLine(); keyEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); keyBox.addView(keyEdit);
        keyBox.addView(button("저장", v -> { String k = keyEdit.getText().toString().trim(); if (k.isEmpty()) return; sp.edit().putString("key", k).apply(); NavService.key = k; keyEdit.setText(""); screen(false); }));
        keyBox.addView(button("앱키 받는 곳 열기 (SK open API)", v -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://openapi.sk.com"))); } catch (ActivityNotFoundException ignored) { } }));
        root.addView(keyBox);

        mainBox = new LinearLayout(this); mainBox.setOrientation(LinearLayout.VERTICAL);
        NavService.mode = Mode.of(sp.getString("mode", "WALK"));
        RadioGroup modes = new RadioGroup(this); modes.setOrientation(LinearLayout.HORIZONTAL);
        for (Mode m : Mode.values()) {
            RadioButton r = new RadioButton(this); r.setId(100 + m.ordinal()); r.setText(m.label); r.setTextSize(18); r.setTextColor(0xFF111111); r.setMinHeight(dp(48));
            modes.addView(r, new RadioGroup.LayoutParams(0, -2, 1));
        }
        modes.check(100 + NavService.mode.ordinal());
        modes.setOnCheckedChangeListener((g, id) -> { NavService.mode = Mode.values()[id - 100]; sp.edit().putString("mode", NavService.mode.name()).apply(); if (NavService.running) startService(new Intent(this, NavService.class)); });
        mainBox.addView(modes);
        LinearLayout row = new LinearLayout(this);
        word = new EditText(this); word.setHint("목적지 (예: 홍대입구역)"); word.setSingleLine(); word.setImeOptions(EditorInfo.IME_ACTION_SEARCH); word.setOnEditorActionListener((v, a, e) -> { search(); return true; });
        row.addView(word, new LinearLayout.LayoutParams(0, -2, 1)); row.addView(button("검색", v -> search())); mainBox.addView(row);
        link = label("", 15, false); mainBox.addView(link); info = label("", 19, true); mainBox.addView(info);
        stop = button("안내 끝내기", v -> { stopService(new Intent(this, NavService.class)); h.postDelayed(this::show, 200); }); mainBox.addView(stop);
        list = new ListView(this); list.setOnItemClickListener((p, v, i, id) -> go(found.get(i))); mainBox.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        mainBox.addView(label("약도·자전거길 © OpenStreetMap 기여자 · 경로 TMAP", 12, false));
        mainBox.addView(button("앱키 바꾸기", v -> screen(true)));
        root.addView(mainBox, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root); screen(NavService.key.isEmpty());
    }
    private void screen(boolean key) { keyBox.setVisibility(key ? View.VISIBLE : View.GONE); mainBox.setVisibility(key ? View.GONE : View.VISIBLE); }
    @Override protected void onResume() { super.onResume(); h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }

    private void show() {
        boolean on = NavService.running; stop.setVisibility(on ? View.VISIBLE : View.GONE);
        link.setText(!on ? "목적지를 고르면 안내가 시작됩니다" : NavService.linked ? "안경 연결됨" : "안경에서 '길안내' 앱을 열어주세요");
        Hud d = NavService.hud;
        info.setText(!on ? "" : d.state.equals("WAIT") ? d.msg : d.state.equals("DONE") ? "도착했습니다" : Hud.m(d.dist) + " " + Turn.name(d.turn) + "\n" + d.dest + "까지 " + Hud.m(d.remain) + " · " + Hud.min(d.secs));
    }
    private void search() {
        String w = word.getText().toString().trim(); if (w.isEmpty()) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(word.getWindowToken(), 0);
        android.location.Location l = NavService.last; double la = l == null ? 0 : l.getLatitude(), lo = l == null ? 0 : l.getLongitude();
        new Thread(() -> {
            List<Tmap.Place> r = null; String err = "";
            try { r = Tmap.search(NavService.key, w, la, lo); } catch (IOException | RuntimeException e) { err = e instanceof java.net.UnknownHostException ? "인터넷 연결을 확인하세요" : String.valueOf(e.getMessage()); }
            final List<Tmap.Place> got = r; final String msg = err;
            runOnUiThread(() -> {
                if (got == null) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); return; }
                if (got.isEmpty()) Toast.makeText(this, "검색 결과가 없습니다", Toast.LENGTH_SHORT).show();
                found.clear(); found.addAll(got); List<String> s = new ArrayList<>(); for (Tmap.Place p : got) s.add(p.name + "\n" + p.addr);
                list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, s));
            });
        }).start();
    }
    private void go(Tmap.Place p) {
        List<String> need = new ArrayList<>(); need.add(Manifest.permission.ACCESS_FINE_LOCATION); need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        if (Build.VERSION.SDK_INT >= 31) need.add(Manifest.permission.BLUETOOTH_CONNECT);
        boolean ok = true; for (String s : need) ok &= checkSelfPermission(s) == PackageManager.PERMISSION_GRANTED;
        if (!ok) { pending = p; if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS); requestPermissions(need.toArray(new String[0]), 1); return; }
        NavService.target = p; startForegroundService(new Intent(this, NavService.class));
        found.clear(); list.setAdapter(null); h.postDelayed(this::show, 200);
    }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        Tmap.Place t = pending; pending = null; if (t == null) return;
        boolean fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED, bt = Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
        if (fine && bt) go(t); else Toast.makeText(this, "정확한 위치와 근처 기기(블루투스) 권한이 필요합니다", Toast.LENGTH_LONG).show();
    }
}
