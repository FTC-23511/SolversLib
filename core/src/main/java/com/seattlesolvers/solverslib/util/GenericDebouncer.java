package com.seattlesolvers.solverslib.util;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * A generic debouncer that works across type.
 * Useful if you have multiple values, like a color sensor to determine red, green, or blue.
 * Or if you needed to detect April Tags.
 *
 * @author Daniel - FTC 7854
 */
public class GenericDebouncer<T> {
    private double debounce;

    private final LongSupplier nanoClock;
    private long previousTime;
    private T state;
    private T lastInput;

    /**
     * Creates a fully specified debouncer
     *
     * @param debounce Debounce time in milliseconds
     * @param initial What the initial value is
     */
    public GenericDebouncer(double debounce, T initial) {
        this(debounce, initial, System::nanoTime);
    }

    /**
     * Creates a fully specified debouncer that reads time from the given clock instead of
     * {@link System#nanoTime()}. A fake clock makes the debouncer deterministic in unit tests.
     *
     * @param debounce Debounce time in milliseconds
     * @param initial What the initial value is
     * @param nanoClock Time source in nanoseconds, only the differences between reads matter
     */
    public GenericDebouncer(double debounce, T initial, LongSupplier nanoClock) {
        this.debounce = debounce;
        this.nanoClock = nanoClock;
        reset(initial);
    }

    /**
     * Changes the debounce time, for example to tune it live.
     * It does not restart a count that is already running.
     *
     * @param debounce Debounce time in milliseconds
     */
    public void setDebounce(double debounce) {
        this.debounce = debounce;
    }

    /**
     * Applies the debouncer to the input stream.
     *
     * @param input The measured value
     * @return The debounced value
     */
    public T calculate(T input) {
        if (!Objects.equals(input, lastInput)) {
            lastInput = input;
            previousTime = nanoClock.getAsLong();
        }

        // This will still work before the first input change
        if (nanoClock.getAsLong() - previousTime >= debounce * 1e6) {
            state = input;
        }

        return state;
    }

    /**
     * Resets the debouncer to a state.
     * Useful if you know for sure something has changed and don't want to wait.
     *
     * @param state The new state of the debouncer
     */
    public void reset(T state) {
        this.previousTime = 0;
        this.state = state;
        this.lastInput = state;
    }
}
