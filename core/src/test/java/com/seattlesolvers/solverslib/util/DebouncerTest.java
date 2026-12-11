package com.seattlesolvers.solverslib.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DebouncerTest {
    private static final long MS = 1_000_000L;

    private long nowNanos = 0;

    private void advanceMs(long ms) {
        nowNanos += ms * MS;
    }

    private Debouncer rising(double ms) {
        return new Debouncer(ms, 0, false, () -> nowNanos);
    }

    @Test
    public void risingEdgeWaitsForTheDebounceTime() {
        Debouncer debouncer = rising(100);

        assertFalse(debouncer.calculate(true));
        advanceMs(99);
        assertFalse(debouncer.calculate(true));
        advanceMs(1);
        assertTrue(debouncer.calculate(true));
    }

    @Test
    public void risingDebouncerDropsAtOnce() {
        Debouncer debouncer = rising(100);
        debouncer.calculate(true);
        advanceMs(100);
        assertTrue(debouncer.calculate(true));

        assertFalse(debouncer.calculate(false));
    }

    @Test
    public void aGlitchRestartsTheCount() {
        Debouncer debouncer = rising(100);
        debouncer.calculate(true);
        advanceMs(90);
        debouncer.calculate(false);
        advanceMs(10);

        assertFalse(debouncer.calculate(true));
        advanceMs(99);
        assertFalse(debouncer.calculate(true));
        advanceMs(1);
        assertTrue(debouncer.calculate(true));
    }

    @Test
    public void fallingEdgeWaitsForTheDebounceTime() {
        Debouncer debouncer = new Debouncer(0, 50, true, () -> nowNanos);

        assertTrue(debouncer.calculate(false));
        advanceMs(49);
        assertTrue(debouncer.calculate(false));
        advanceMs(1);
        assertFalse(debouncer.calculate(false));
    }

    @Test
    public void bothEdgesAreDelayed() {
        Debouncer debouncer = new Debouncer(20, 40, false, () -> nowNanos);

        debouncer.calculate(true);
        advanceMs(20);
        assertTrue(debouncer.calculate(true));

        debouncer.calculate(false);
        advanceMs(39);
        assertTrue(debouncer.calculate(false));
        advanceMs(1);
        assertFalse(debouncer.calculate(false));
    }

    @Test
    public void zeroDebounceFollowsTheInputAtOnce() {
        Debouncer debouncer = rising(0);

        assertTrue(debouncer.calculate(true));
        assertFalse(debouncer.calculate(false));
    }

    @Test
    public void initialStateIsKeptUntilTheInputChangesLongEnough() {
        Debouncer debouncer = new Debouncer(30, 30, true, () -> nowNanos);

        assertTrue(debouncer.calculate(true));
        advanceMs(1_000);
        assertTrue(debouncer.calculate(true));
    }

    @Test
    public void resetForcesTheState() {
        Debouncer debouncer = rising(100);
        debouncer.calculate(true);
        advanceMs(10);

        debouncer.reset(true);

        assertTrue(debouncer.calculate(true));
        assertFalse(debouncer.calculate(false));
    }

    @Test
    public void changingTheRisingTimeKeepsTheCountRunning() {
        Debouncer debouncer = rising(100);
        debouncer.calculate(true);
        advanceMs(60);
        assertFalse(debouncer.calculate(true));

        debouncer.setDebounceRising(50);

        assertTrue(debouncer.calculate(true));
    }

    @Test
    public void changingTheRisingTimeToALongerOneDelaysTheOutput() {
        Debouncer debouncer = rising(10);
        debouncer.calculate(true);
        advanceMs(10);
        debouncer.setDebounceRising(100);

        // state was not yet latched, so the longer time applies to the count already running
        assertFalse(debouncer.calculate(true));
        advanceMs(90);
        assertTrue(debouncer.calculate(true));
    }

    @Test
    public void changingTheFallingTimeKeepsTheCountRunning() {
        Debouncer debouncer = new Debouncer(0, 100, true, () -> nowNanos);
        debouncer.calculate(false);
        advanceMs(60);
        assertTrue(debouncer.calculate(false));

        debouncer.setDebounceFalling(50);

        assertFalse(debouncer.calculate(false));
    }

    @Test
    public void defaultClockStillWorks() {
        Debouncer debouncer = new Debouncer(0);

        assertTrue(debouncer.calculate(true));
    }
}
