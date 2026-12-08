package com.seattlesolvers.solverslib.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GenericDebouncerTest {
    private enum Color { RED, GREEN, BLUE }

    private static final long MS = 1_000_000L;

    private long nowNanos = 0;

    private void advanceMs(long ms) {
        nowNanos += ms * MS;
    }

    private GenericDebouncer<Color> debouncer(double ms) {
        return new GenericDebouncer<>(ms, Color.RED, () -> nowNanos);
    }

    @Test
    public void keepsTheInitialValueWhileTheInputIsTheSame() {
        GenericDebouncer<Color> debouncer = debouncer(100);

        assertEquals(Color.RED, debouncer.calculate(Color.RED));
        advanceMs(1_000);
        assertEquals(Color.RED, debouncer.calculate(Color.RED));
    }

    @Test
    public void aNewValueOnlyAppearsAfterTheDebounceTime() {
        GenericDebouncer<Color> debouncer = debouncer(100);

        assertEquals(Color.RED, debouncer.calculate(Color.GREEN));
        advanceMs(99);
        assertEquals(Color.RED, debouncer.calculate(Color.GREEN));
        advanceMs(1);
        assertEquals(Color.GREEN, debouncer.calculate(Color.GREEN));
    }

    @Test
    public void changingTheInputRestartsTheCount() {
        GenericDebouncer<Color> debouncer = debouncer(100);
        debouncer.calculate(Color.GREEN);
        advanceMs(90);
        debouncer.calculate(Color.BLUE);
        advanceMs(90);

        assertEquals(Color.RED, debouncer.calculate(Color.BLUE));
        advanceMs(10);
        assertEquals(Color.BLUE, debouncer.calculate(Color.BLUE));
    }

    @Test
    public void resetForcesTheValue() {
        GenericDebouncer<Color> debouncer = debouncer(100);
        debouncer.calculate(Color.GREEN);

        debouncer.reset(Color.BLUE);

        assertEquals(Color.BLUE, debouncer.calculate(Color.BLUE));
    }

    @Test
    public void changingTheTimeKeepsTheCountRunning() {
        GenericDebouncer<Color> debouncer = debouncer(100);
        debouncer.calculate(Color.GREEN);
        advanceMs(60);
        assertEquals(Color.RED, debouncer.calculate(Color.GREEN));

        debouncer.setDebounce(50);

        assertEquals(Color.GREEN, debouncer.calculate(Color.GREEN));
    }

    @Test
    public void defaultClockStillWorks() {
        GenericDebouncer<Color> debouncer = new GenericDebouncer<>(0, Color.RED);

        assertEquals(Color.GREEN, debouncer.calculate(Color.GREEN));
    }
}
