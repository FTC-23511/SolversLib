package com.seattlesolvers.solverslib.util;

import java.util.function.LongSupplier;

/**
 * A filter to eliminate unwanted quick on/off cycles (termed “bounces”).
 * These cycles are usually due to a sensor error like noise or reflections
 * and not the actual event the sensor is trying to record.
 * More powerful version of WPILib's Debouncer.
 *
 * @author Daniel - FTC 7854
 */
public class Debouncer {
    /** Type of debouncing to perform. */
    public enum DebounceType {
        /** Rising edge. */
        Rising,
        /** Falling edge. */
        Falling,
        /** Both rising and falling edges. */
        Both
    }

    private double debounceRising;
    private double debounceFalling;

    private final LongSupplier nanoClock;
    private long previousTime;
    private boolean state;
    private boolean lastInput;

    /**
     * Creates a fully specified debouncer
     *
     * @param debounceRising Debounce time on the rising edge in milliseconds
     * @param debounceFalling Debounce time on the falling edge in milliseconds
     * @param initial If it is initially true or falling false
     */
    public Debouncer(double debounceRising, double debounceFalling, boolean initial) {
        this(debounceRising, debounceFalling, initial, System::nanoTime);
    }

    /**
     * Creates a fully specified debouncer that reads time from the given clock instead of
     * {@link System#nanoTime()}. A fake clock makes the debouncer deterministic in unit tests.
     *
     * @param debounceRising Debounce time on the rising edge in milliseconds
     * @param debounceFalling Debounce time on the falling edge in milliseconds
     * @param initial If it is initially true or falling false
     * @param nanoClock Time source in nanoseconds, only the differences between reads matter
     */
    public Debouncer(double debounceRising, double debounceFalling, boolean initial, LongSupplier nanoClock) {
        this.debounceRising = debounceRising;
        this.debounceFalling = debounceFalling;
        this.nanoClock = nanoClock;
        reset(initial);
    }

    /**
     * Changes the debounce time on the rising edge, for example to tune it live.
     * It does not restart a count that is already running.
     *
     * @param debounceRising Debounce time on the rising edge in milliseconds
     */
    public void setDebounceRising(double debounceRising) {
        this.debounceRising = debounceRising;
    }

    /**
     * Changes the debounce time on the falling edge, for example to tune it live.
     * It does not restart a count that is already running.
     *
     * @param debounceFalling Debounce time on the falling edge in milliseconds
     */
    public void setDebounceFalling(double debounceFalling) {
        this.debounceFalling = debounceFalling;
    }

    /**
     * Creates a WPILib style debouncer.
     * For more versatility, use {@link #Debouncer(double, double, boolean)}<br>
     * {@link DebounceType#Rising} - rising edge: {@code debounce}, falling edge: {@code 0}, initially {@code false}<br>
     * {@link DebounceType#Falling} - rising edge: {@code 0}, falling edge: {@code debounce}, initially {@code true}<br>
     * {@link DebounceType#Both} - rising edge: {@code debounce}, falling edge: {@code debounce}, initially {@code false}
     *
     * @param debounce Debounce time in milliseconds
     * @param type Rising, falling, or both edges
     */
    public Debouncer(double debounce, DebounceType type) {
        this(
                type == DebounceType.Falling ? 0 : debounce,
                type == DebounceType.Rising ? 0 : debounce,
                type == DebounceType.Falling
        );
    }

    /**
     * Creates a rising edge debouncer.
     * Equivalent to {@code Debouncer(debounceRising, DebounceType.Rising);}
     *
     * @param debounceRising Debounce time on the rising edge in milliseconds
     */
    public Debouncer(double debounceRising) {
        this(debounceRising, 0, false);
    }

    /**
     * Applies the debouncer to the input stream.
     *
     * @param input The measured value
     * @return The debounced value
     */
    public boolean calculate(boolean input) {
        if (input != lastInput) {
            lastInput = input;
            previousTime = nanoClock.getAsLong();
        }

        double debounce = input ? debounceRising : debounceFalling;

        // This will still work before the first input change
        if (nanoClock.getAsLong() - previousTime >= debounce * 1e6) {
            state = input;
        }

        return state;
    }

    /**
     * Resets the debouncer to true or false.
     * Useful if you know for sure something has changed and don't want to wait.
     *
     * @param state The new state of the debouncer
     */
    public void reset(boolean state) {
        this.previousTime = 0;
        this.state = state;
        this.lastInput = state;
    }
}
