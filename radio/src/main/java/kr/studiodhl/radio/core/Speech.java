package kr.studiodhl.radio.core;

/** The parts of voice search that need no Android: when to stop listening, and text clean-up. */
public final class Speech {
    public static final int SAMPLE_RATE = 16000;
    /** 50 ms. */
    public static final int FRAME = SAMPLE_RATE / 20;
    public static final int MAX_FRAMES = 20 * 9;
    private static final int WARM_UP_FRAMES = 4;
    private static final int START_FRAMES = 3;
    private static final int END_FRAMES = 22;
    private static final float MIN_LEVEL = 0.004f;

    private int frames;
    private int loudInRow;
    private int quietInRow;
    private boolean started;
    private float noise = -1f;

    /** Feed one frame's level; returns true once the speaker has finished. */
    public boolean finished(final float level) {
        frames++;
        if (frames > WARM_UP_FRAMES && level > 0.0001f) {
            noise = noise < 0 || level < noise ? level : noise * 1.01f;
            if (level > Math.max(noise * 3f, MIN_LEVEL)) {
                loudInRow++;
                quietInRow = 0;
                started |= loudInRow >= START_FRAMES;
            } else {
                loudInRow = 0;
                quietInRow++;
            }
        } else {
            quietInRow++;
        }
        return started && quietInRow >= END_FRAMES || frames >= MAX_FRAMES;
    }

    public boolean hasStarted() {
        return started;
    }

    public static float level(final short[] audio, final int from, final int count) {
        double mean = 0;
        for (int i = from; i < from + count; i++) {
            mean += audio[i];
        }
        mean /= Math.max(count, 1);
        double sum = 0;
        for (int i = from; i < from + count; i++) {
            sum += (audio[i] - mean) * (audio[i] - mean);
        }
        return (float) (Math.sqrt(sum / Math.max(count, 1)) / 32768.0);
    }

    /** To floats, with quiet recordings turned up and a little silence at the end. */
    public static float[] prepare(final short[] audio, final int count) {
        int peak = 1;
        for (int i = 0; i < count; i++) {
            peak = Math.max(peak, Math.abs((int) audio[i]));
        }
        final float gain = Math.min(20f, Math.max(1f, 0.6f * 32768f / peak)) / 32768f;
        final float[] samples = new float[count + SAMPLE_RATE / 2];
        for (int i = 0; i < count; i++) {
            samples[i] = audio[i] * gain;
        }
        return samples;
    }

    /** "듄 파트 쓰리 예고편 보여 줘." becomes "듄 파트 쓰리 예고편". */
    public static String toQuery(final String heard) {
        final String text = heard.replaceAll("[.?!,~]+", " ").replaceAll("\\s+", " ").trim();
        final String query = text.replaceAll("를?( 좀)? ?"
                + "(보여|틀어|들려|찾아|검색해|재생해) ?(줘|줘요|주세요|줄래|봐)$", "").trim();
        return query.isEmpty() ? text : query;
    }
}
