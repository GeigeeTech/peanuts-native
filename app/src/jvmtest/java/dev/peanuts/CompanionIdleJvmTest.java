// CompanionIdle on the JVM (tests/test_companion_oled.py): OLED protection's timing and the line's places; prints "ok <n>" or throws
package dev.peanuts;

public final class CompanionIdleJvmTest {
    private static int n;

    private static void eq(Object want, Object got) {
        n++;
        if (!String.valueOf(want).equals(String.valueOf(got))) throw new AssertionError("\nwant: " + want + "\n got: " + got);
    }

    private static void yes(boolean b, String what) { n++; if (!b) throw new AssertionError(what); }

    public static void main(String[] a) {
        final long t0 = 1_000_000L, idle = CompanionIdle.IDLE_MS;

        // on by default on the AYN Thor only (android.os.Build: MANUFACTURER "AYN", MODEL "AYN Thor" on the device)
        eq(true, CompanionIdle.onByDefault("AYN", "AYN Thor"));
        eq(true, CompanionIdle.onByDefault(" ayn ", "Thor"));
        eq(false, CompanionIdle.onByDefault("AYN", "Odin 2"));
        eq(false, CompanionIdle.onByDefault("Google", "Thor"));
        eq(false, CompanionIdle.onByDefault("AYANEO", "AYN Thor"));
        eq(false, CompanionIdle.onByDefault(null, "AYN Thor"));
        eq(false, CompanionIdle.onByDefault("AYN", null));

        // a minute without a touch covers the screen, not a moment before
        CompanionIdle c = new CompanionIdle(t0);
        eq(false, c.tick(t0 + idle - 1));
        eq(true, c.tick(t0 + idle));
        eq(0L, c.coveredFor(t0 + idle));
        eq(t0 + idle, c.coveredAt());

        // a touch at 59 s starts the minute over
        c = new CompanionIdle(t0);
        eq(false, c.touched(t0 + 59_000));
        eq(false, c.tick(t0 + idle));
        eq(false, c.tick(t0 + 59_000 + idle - 1));
        eq(true, c.tick(t0 + 59_000 + idle));

        // the tap that wakes the screen says so (it goes no further), and the next minute starts from it
        long woke = t0 + idle + 5_000;
        eq(true, c.touched(woke));
        eq(false, c.covered());
        eq(-1L, c.coveredFor(woke));
        eq(false, c.touched(woke + 10));   // a touch on the page itself is passed on
        eq(false, c.tick(woke + 10 + idle - 1));
        eq(true, c.tick(woke + 10 + idle));

        // shown again: the page, and a whole minute
        c.reset(woke + 100_000);
        eq(false, c.covered());
        eq(false, c.tick(woke + 100_000 + idle - 1));

        // the cover fades in, then is black; without animations at once
        eq(0f, CompanionIdle.coverAlpha(0, true));
        eq(0.5f, CompanionIdle.coverAlpha(CompanionIdle.COVER_FADE_MS / 2, true));
        eq(1f, CompanionIdle.coverAlpha(CompanionIdle.COVER_FADE_MS, true));
        eq(1f, CompanionIdle.coverAlpha(0, false));
        eq(0f, CompanionIdle.coverAlpha(-1, true));

        // a round, as the Persona 5 Royal page's: 10,940 ms; the line in 250 ms, held 4 s, out 250 ms, then the ring for 6,440 ms; then the line again
        long f = CompanionIdle.COVER_FADE_MS, tf = CompanionIdle.TEXT_FADE_MS, hold = CompanionIdle.TEXT_HOLD_MS, text = CompanionIdle.TEXT_MS;
        long rf = CompanionIdle.RING_FADE_MS, ring = CompanionIdle.RING_MS, cycle = CompanionIdle.CYCLE_MS;
        eq(10_940L, cycle);
        eq(4_500L, text);
        eq(cycle, text + ring);
        // the line: none while the cover fades in, then in, held, out
        eq(0f, CompanionIdle.textAlpha(f - 1, true));
        eq(-1L, CompanionIdle.phase(f - 1));
        eq(0L, CompanionIdle.phase(f));
        eq(0f, CompanionIdle.textAlpha(f, true));
        eq(0.5f, CompanionIdle.textAlpha(f + tf / 2, true));
        eq(1f, CompanionIdle.textAlpha(f + tf, true));
        eq(1f, CompanionIdle.textAlpha(f + tf + hold, true));
        eq(0.5f, CompanionIdle.textAlpha(f + tf + hold + tf / 2, true));
        eq(0f, CompanionIdle.textAlpha(f + text, true));
        // the ring: none with the line, then in, drawing and clearing, out, and gone before the line comes back
        eq(0f, CompanionIdle.ringAlpha(f + text - 1, true));
        eq(-1L, CompanionIdle.ringMs(f + text - 1));
        eq(0L, CompanionIdle.ringMs(f + text));
        eq(0f, CompanionIdle.ringAlpha(f + text, true));
        eq(0.5f, CompanionIdle.ringAlpha(f + text + rf / 2, true));
        eq(1f, CompanionIdle.ringAlpha(f + text + ring / 2, true));
        eq(ring / 2, CompanionIdle.ringMs(f + text + ring / 2));
        eq(0.5f, CompanionIdle.ringAlpha(f + text + ring - rf / 2, true));
        yes(CompanionIdle.ringAlpha(f + cycle - 1, true) < 0.01f, "the ring has faded out at the round's end");
        for (long t = f; t < f + 3 * cycle; t += 7)   // never both at once
            yes(CompanionIdle.textAlpha(t, true) == 0f || CompanionIdle.ringAlpha(t, true) == 0f, "the line or the ring at " + t);
        // round after round
        eq(0L, CompanionIdle.phase(f + cycle));
        eq(0f, CompanionIdle.ringAlpha(f + cycle, true));
        eq(1f, CompanionIdle.textAlpha(f + cycle + tf, true));   // the line again
        eq(1f, CompanionIdle.ringAlpha(f + 2 * cycle + text + ring / 2, true));
        // without animations the line shows and goes at once for its time, and there is no ring
        eq(1f, CompanionIdle.textAlpha(f, false));
        eq(1f, CompanionIdle.textAlpha(f + tf + hold - 1, false));
        eq(0f, CompanionIdle.textAlpha(f + tf + hold, false));
        eq(0f, CompanionIdle.ringAlpha(f + text + ring / 2, false));

        // the ring's arc: from nothing at the top, drawn round to a full circle at half time, then its tail follows round until nothing is left
        float[] arc = CompanionIdle.ringArc(0);
        eq(0f, arc[0]);
        eq(0f, arc[1]);
        arc = CompanionIdle.ringArc(ring / 4);
        eq(0f, arc[0]);
        eq(180f, arc[1]);   // eased: half the way at half its time
        arc = CompanionIdle.ringArc(ring / 2);
        eq(0f, arc[0]);
        eq(360f, arc[1]);
        arc = CompanionIdle.ringArc(ring * 3 / 4);
        eq(180f, arc[0]);
        eq(180f, arc[1]);
        arc = CompanionIdle.ringArc(ring);
        eq(360f, arc[0]);
        eq(0f, arc[1]);
        yes(CompanionIdle.ringArc(ring / 20)[1] < 360f / 20, "eased: slow at its start");
        float last = -1f;
        for (long t = 0; t <= ring / 2; t += 10) { float sw = CompanionIdle.ringArc(t)[1]; yes(sw >= last, "it only grows while it draws, at " + t); last = sw; }
        for (long t = ring / 2; t <= ring; t += 10) { float[] r = CompanionIdle.ringArc(t); yes(Math.abs(r[0] + r[1] - 360f) < 0.01f, "its head stays at the top while it clears, at " + t); }
        eq(360f, CompanionIdle.ringArc(ring + 500)[0]);   // past its time: cleared
        eq(0f, CompanionIdle.ringArc(-5)[1]);

        System.out.println("ok " + n);
    }
}
