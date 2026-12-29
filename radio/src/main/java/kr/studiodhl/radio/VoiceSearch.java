package kr.studiodhl.radio;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import kr.studiodhl.radio.core.Speech;

import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;

/**
 * Korean voice search that runs on the glasses, which have no speech service of their own.
 * The recording never leaves the device; only the recognised words are searched.
 */
public final class VoiceSearch {
    private static final String TAG = "VoiceSearch";
    private static final int PERMISSION_REQUEST = 4022;
    private static final String[] SOURCES = {
            "https://github.com/4sssslee-dhl/-/releases/download/apk/",
            "https://huggingface.co/k2-fsa/sherpa-onnx-zipformer-korean-2024-06-24/resolve/main/"
    };
    private static final String ENCODER = "encoder-epoch-99-avg-1.int8.onnx";
    private static final String DECODER = "decoder-epoch-99-avg-1.int8.onnx";
    private static final String JOINER = "joiner-epoch-99-avg-1.int8.onnx";
    private static final String TOKENS = "tokens.txt";
    private static final String[][] FILES = {
            {TOKENS, "016bdf0965029263b7ad01b742366ee542ef0bef38261510e8176ff6f2e9e668"},
            {JOINER, "eb654db1ea2cc9d63474855f65958b6059084692a9f2eb4f3812aceb1e416a20"},
            {DECODER, "2cc8c04ea080a657c18ebc59702e6b049cef08163eba5d68ac5bf707925cb0fb"},
            {ENCODER, "8b196d723421a0513c98ec25da2c43420c029e817f5e4a90b29ff80291c0af2b"}
    };
    private static final long TOTAL_BYTES = 76_271_087L;

    private final Activity activity;
    private final Consumer<String> onQuery;
    @Nullable
    private final Runnable onCancel;
    private final File folder;
    private final Dialog dialog;
    private final TextView title;
    private final TextView detail;
    private volatile boolean closed;
    private volatile boolean finishNow;
    private volatile boolean listening;
    private volatile boolean busy;

    private VoiceSearch(@NonNull final Activity activity,
                             @NonNull final Consumer<String> onQuery,
                             @Nullable final Runnable onCancel) {
        this.activity = activity;
        this.onQuery = onQuery;
        this.onCancel = onCancel;
        folder = new File(activity.getFilesDir(), "speech-ko");
        title = text(30, Typeface.BOLD);
        detail = text(18, Typeface.NORMAL);

        final LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setBackgroundColor(Color.BLACK);
        panel.addView(title);
        panel.addView(detail);

        dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(panel, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (dialog.getWindow() != null) {
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        panel.setOnClickListener(v -> tapped());
        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                    tapped();
                } else if (keyCode == KeyEvent.KEYCODE_BACK) {
                    dialog.cancel();
                }
            }
            return true;
        });
        dialog.setOnCancelListener(d -> {
            if (this.onCancel != null) {
                this.onCancel.run();
            }
        });
        dialog.setOnDismissListener(d -> closed = true);
    }

    public static void show(@NonNull final Activity activity,
                            @NonNull final Consumer<String> onQuery,
                            @Nullable final Runnable onCancel) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        final VoiceSearch search = new VoiceSearch(activity, onQuery, onCancel);
        search.dialog.show();
        search.start();
    }

    private void tapped() {
        if (listening) {
            finishNow = true;
        } else if (!busy) {
            start();
        }
    }

    private void start() {
        busy = true;
        finishNow = false;
        say("준비 중", "");
        new Thread(this::run, "rokid-voice").start();
    }

    private void run() {
        String heard = null;
        try {
            if (waitForPermission() && download()) {
                heard = listen();
            }
        } catch (final IOException e) {
            Log.w(TAG, "download", e);
            say("받지 못했어요", "와이파이를 확인하고\n탭하면 이어서 받아요");
            busy = false;
            return;
        } catch (final Throwable e) {
            Log.e(TAG, "voice search", e);
            say("음성 검색 오류", e.getClass().getSimpleName() + "\n" + e.getMessage()
                    + "\n탭하면 다시 해요");
            busy = false;
            return;
        }
        if (heard != null && !closed) {
            final String query = Speech.toQuery(heard);
            if (query.isEmpty()) {
                say("못 들었어요", "탭하고 다시 말해 주세요");
            } else {
                activity.runOnUiThread(() -> {
                    if (!closed && !activity.isFinishing() && !activity.isDestroyed()) {
                        dialog.dismiss();
                        onQuery.accept(query);
                    }
                });
            }
        }
        busy = false;
    }

    private boolean hasPermission() {
        return activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean waitForPermission() throws InterruptedException {
        if (hasPermission()) {
            return true;
        }
        say("마이크 허용", "마이크를 허용해 주세요");
        activity.runOnUiThread(() -> activity.requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, PERMISSION_REQUEST));
        for (int i = 0; i < 120 && !closed; i++) {
            Thread.sleep(250);
            if (hasPermission()) {
                return true;
            }
        }
        say("마이크 허용이 필요해요", "탭하면 다시 물어봐요");
        return false;
    }

    /** Fetches the speech files once; an interrupted download carries on where it stopped. */
    private boolean download() throws Exception {
        long done = 0;
        for (final String[] file : FILES) {
            final File target = new File(folder, file[0]);
            if (!target.exists()) {
                fetch(file[0], file[1], target, done);
            }
            if (closed) {
                return false;
            }
            done += target.length();
        }
        return true;
    }

    private void fetch(final String name, final String hash, final File target, final long before)
            throws Exception {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("mkdirs");
        }
        final File part = new File(folder, name + ".part");
        IOException failure = null;
        for (final String source : SOURCES) {
            try {
                fetchFrom(new URL(source + name), part, before);
                if (closed) {
                    return;
                }
                if (hash.equals(sha256(part)) && part.renameTo(target)) {
                    return;
                }
                part.delete();
                failure = new IOException("bad file " + name);
            } catch (final IOException e) {
                failure = e;
            }
        }
        throw failure;
    }

    private void fetchFrom(final URL url, final File part, final long before) throws IOException {
        final long have = part.length();
        final HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(20_000);
        connection.setRequestProperty("Accept-Encoding", "identity");
        if (have > 0) {
            connection.setRequestProperty("Range", "bytes=" + have + "-");
        }
        try {
            final int code = connection.getResponseCode();
            if (code == 416) {
                return; // already complete; the hash decides
            }
            if (code != 200 && code != 206) {
                throw new IOException("HTTP " + code);
            }
            long size = code == 206 ? have : 0;
            int shown = -1;
            final byte[] buffer = new byte[65536];
            try (InputStream in = connection.getInputStream();
                 FileOutputStream out = new FileOutputStream(part, code == 206)) {
                int read;
                while (!closed && (read = in.read(buffer)) >= 0) {
                    out.write(buffer, 0, read);
                    size += read;
                    final int percent = (int) Math.min(99, (before + size) * 100 / TOTAL_BYTES);
                    if (percent != shown) {
                        shown = percent;
                        say("처음 한 번만 준비 " + percent + "%",
                                "한국어 알아듣는 파일을 받아요\n와이파이를 켜 두세요");
                    }
                }
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String sha256(final File file) throws Exception {
        final MessageDigest digest = MessageDigest.getInstance("SHA-256");
        final byte[] buffer = new byte[65536];
        try (InputStream in = new FileInputStream(file)) {
            int read;
            while ((read = in.read(buffer)) >= 0) {
                digest.update(buffer, 0, read);
            }
        }
        final StringBuilder hex = new StringBuilder();
        for (final byte b : digest.digest()) {
            hex.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        }
        return hex.toString();
    }

    private String listen() throws Exception {
        // Loads while the user is speaking, so there is little left to wait for afterwards.
        final FutureTask<OfflineRecognizer> loading = new FutureTask<>(this::load);
        new Thread(loading, "rokid-voice-load").start();
        final short[] audio = new short[Speech.FRAME * Speech.MAX_FRAMES];
        final int count;
        try {
            count = record(audio);
        } catch (final Exception e) {
            new Thread(() -> release(loading)).start();
            throw e;
        }
        if (closed) {
            release(loading);
            return null;
        }
        say("찾는 중", "");
        final OfflineRecognizer recognizer = loading.get();
        try {
            final OfflineStream stream = recognizer.createStream();
            try {
                stream.acceptWaveform(Speech.prepare(audio, count), Speech.SAMPLE_RATE);
                final long since = SystemClock.elapsedRealtime();
                recognizer.decode(stream);
                Log.i(TAG, "decoded in " + (SystemClock.elapsedRealtime() - since) + " ms");
                return recognizer.getResult(stream).getText();
            } finally {
                stream.release();
            }
        } finally {
            recognizer.release(); // the video player needs the memory more
        }
    }

    private static void release(final FutureTask<OfflineRecognizer> loading) {
        try {
            loading.get().release();
        } catch (final Exception e) {
            Log.w(TAG, "load", e);
        }
    }

    private OfflineRecognizer load() {
        final OfflineRecognizerConfig config = new OfflineRecognizerConfig();
        final OfflineModelConfig model = config.getModelConfig();
        model.getTransducer().setEncoder(new File(folder, ENCODER).getPath());
        model.getTransducer().setDecoder(new File(folder, DECODER).getPath());
        model.getTransducer().setJoiner(new File(folder, JOINER).getPath());
        model.setTokens(new File(folder, TOKENS).getPath());
        model.setModelType("transducer");
        model.setNumThreads(2);
        return new OfflineRecognizer(null, config);
    }

    private int record(final short[] audio) throws IOException {
        IllegalStateException failure = null;
        for (final int source : new int[]{MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.VOICE_RECOGNITION}) {
            try {
                return record(source, audio);
            } catch (final IllegalArgumentException | IllegalStateException e) {
                failure = new IllegalStateException("mic", e);
            }
        }
        throw failure;
    }

    @SuppressLint("MissingPermission")
    private int record(final int source, final short[] audio) throws IOException {
        final int minimum = AudioRecord.getMinBufferSize(Speech.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        final AudioRecord recorder = new AudioRecord(source, Speech.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                Math.max(minimum, Speech.SAMPLE_RATE));
        try {
            if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new IllegalStateException("mic");
            }
            recorder.startRecording();
            finishNow = false;
            listening = true;
            say("말씀하세요", "방송 이름을 말해 주세요");
            final long since = SystemClock.elapsedRealtime();
            final Speech speech = new Speech();
            boolean told = false;
            int total = 0;
            while (!closed && !finishNow && total + Speech.FRAME <= audio.length) {
                int filled = 0;
                while (filled < Speech.FRAME) {
                    final int read = recorder.read(audio, total + filled,
                            Speech.FRAME - filled);
                    if (read <= 0) {
                        throw new IllegalStateException("mic read " + read);
                    }
                    filled += read;
                }
                final boolean finished = speech.finished(Speech.level(audio, total, filled));
                total += filled;
                if (!told && speech.hasStarted()) {
                    told = true;
                    say("듣고 있어요", "말을 멈추면 바로 찾아요");
                }
                if (finished) {
                    break;
                }
            }
            Log.i(TAG, "recorded " + (SystemClock.elapsedRealtime() - since) + " ms");
            return total;
        } finally {
            listening = false;
            recorder.release();
        }
    }

    private void say(@NonNull final String big, @NonNull final String small) {
        activity.runOnUiThread(() -> {
            Log.i(TAG, "screen: " + big.replaceAll("[0-9]%", "0%"));
            title.setText(big);
            detail.setText(small);
        });
    }

    private TextView text(final int sp, final int style) {
        final TextView view = new TextView(activity);
        view.setTextColor(0xFF00FF66);
        view.setTextSize(sp);
        view.setTypeface(Typeface.DEFAULT, style);
        view.setGravity(Gravity.CENTER);
        view.setPadding(24, 12, 24, 12);
        return view;
    }
}
