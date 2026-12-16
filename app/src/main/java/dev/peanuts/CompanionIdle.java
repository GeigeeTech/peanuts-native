package dev.peanuts;

/**
 * OLED protection for a companion on a screen of its own (CompanionPage; Settings › Screens › OLED protection, on by default on the AYN Thor
 * ({@link #onByDefault}), off elsewhere; the in-game menu's Peanuts tab turns it off or on for one game). A companion page holds
 * still for minutes while a game is played on the controller, which marks an OLED panel. After {@link #IDLE_MS} without a touch on the page the screen
 * goes black (pure black: an OLED panel's pixels are off) and the same round comes again and again, as the Persona 5 Royal companion's own OLED protection
 * does: a short line in the centre that says how to bring the page back fades in, stays and fades out, then a thin white ring draws itself and clears
 * ({@link #ringArc}), and the line comes back ({@link #CYCLE_MS} a round). Only touches on the page count; the controller belongs to the game. The first tap
 * on the black screen brings the page back and goes no further, so it presses nothing on the page.
 * <p>
 * Pure Java, times in milliseconds of one clock (SystemClock.elapsedRealtime on the device): the JVM test CompanionIdleJvmTest checks it.
 */
public final class CompanionIdle {
    /** No touch on the page this long: the screen goes black */
    public static final long IDLE_MS = 60_000L;
    /** The black cover's fade in */
    public static final long COVER_FADE_MS = 300L;
    /** The line's fades (in, and out) and the time it stays between them */
    public static final long TEXT_FADE_MS = 250L, TEXT_HOLD_MS = 4_000L;
    /** The ring after the line: its fades and the whole time it shows, fades included (the time of the Persona 5 Royal page's animation) */
    public static final long RING_FADE_MS = 250L, RING_MS = 6_440L;
    /** One round: the line, then the ring; then the line again */
    public static final long TEXT_MS = TEXT_FADE_MS + TEXT_HOLD_MS + TEXT_FADE_MS, CYCLE_MS = TEXT_MS + RING_MS;
    public static final String TEXT = "OLED protection. Tap to resume.";

    private long touchedAt;
    private long coveredAt = -1;

    /** The setting's default for a device (android.os.Build.MANUFACTURER and MODEL): on for the AYN Thor, whose second screen is an OLED panel that shows the
     *  companion for hours, off for any other device. Null or blank names are another device */
    public static boolean onByDefault(String maker, String model) {
        if (maker == null || model == null) return false;
        return maker.trim().equalsIgnoreCase("AYN") && model.toLowerCase(java.util.Locale.ROOT).contains("thor");
    }

    public CompanionIdle(long now) { touchedAt = now; }

    /** The page is shown again (its window made or started again): uncovered, and the wait starts over */
    public void reset(long now) { touchedAt = now; coveredAt = -1; }

    /** A touch on the page or on the black screen. True when it uncovered the screen: that touch goes no further */
    public boolean touched(long now) {
        touchedAt = now;
        if (coveredAt < 0) return false;
        coveredAt = -1;
        return true;
    }

    /** Called with the page's frames: covers the screen once the page has gone {@link #IDLE_MS} without a touch. Returns whether it is covered */
    public boolean tick(long now) {
        if (coveredAt < 0 && now - touchedAt >= IDLE_MS) coveredAt = now;
        return coveredAt >= 0;
    }

    public boolean covered() { return coveredAt >= 0; }

    /** How long the screen has been covered, -1 when it is not */
    public long coveredFor(long now) { return coveredAt < 0 ? -1 : Math.max(0, now - coveredAt); }

    /** When it was covered (a seed for the line's places), -1 when it is not */
    public long coveredAt() { return coveredAt; }

    /** The black cover's opacity this long after it came; without animations (the system's animator scale 0) it is black at once */
    public static float coverAlpha(long since, boolean fades) {
        if (since < 0) return 0f;
        if (!fades || since >= COVER_FADE_MS) return 1f;
        return since / (float) COVER_FADE_MS;
    }

    /** How far into its round this is, -1 before the first */
    public static long phase(long since) { return since < COVER_FADE_MS ? -1 : (since - COVER_FADE_MS) % CYCLE_MS; }

    /** The line's opacity this long after the cover came: in, held, out, then nothing while the ring shows. Without animations it shows and goes at once */
    public static float textAlpha(long since, boolean fades) {
        long t = phase(since);
        if (t < 0 || t >= TEXT_MS) return 0f;
        if (!fades) return t < TEXT_FADE_MS + TEXT_HOLD_MS ? 1f : 0f;
        return fade(t, TEXT_MS, TEXT_FADE_MS);
    }

    /** The ring's opacity: after the line, in, drawing and clearing, out. Without animations (the system's animator scale 0) there is no ring, only the line */
    public static float ringAlpha(long since, boolean fades) {
        long t = ringMs(since);
        if (t < 0 || !fades) return 0f;
        return fade(t, RING_MS, RING_FADE_MS);
    }

    /** How long the ring has shown in this round (its drawing's clock), -1 while it does not */
    public static long ringMs(long since) {
        long t = phase(since);
        return t < TEXT_MS ? -1 : t - TEXT_MS;
    }

    /** The ring's arc ms into its showing, in degrees clockwise from the top: {start, sweep}. The first half it draws itself from the top round to a full
     *  circle, the second its tail follows round to the top until nothing is left; both eased in and out */
    public static float[] ringArc(long ms) {
        float half = RING_MS / 2f, t = Math.max(0f, Math.min(RING_MS, ms));
        if (t < half) return new float[] {0f, 360f * ease(t / half)};
        float e = ease((t - half) / half);
        return new float[] {360f * e, 360f * (1f - e)};
    }

    /** Slow at both ends (smootherstep) */
    static float ease(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return Math.min(1f, x * x * x * (x * (x * 6f - 15f) + 10f));   // float rounding went a hair past 1 near the end
    }

    /** Opacity at t of something shown for length with a fade of fadeMs at each end */
    private static float fade(long t, long length, long fadeMs) {
        if (t < 0 || t >= length) return 0f;
        if (t < fadeMs) return t / (float) fadeMs;
        if (t > length - fadeMs) return (length - t) / (float) fadeMs;
        return 1f;
    }
}
