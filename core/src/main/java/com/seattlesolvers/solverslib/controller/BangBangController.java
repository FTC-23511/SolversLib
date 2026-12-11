package com.seattlesolvers.solverslib.controller;

import com.seattlesolvers.solverslib.util.MathUtils;

/**
 * A bang-bang (on/off) controller, based on the WPILib BangBangController, for velocity control
 * of high-inertia mechanisms such as flywheels. Set the motor to FLOAT (coast) zero power
 * behavior, otherwise braking fights the controller.
 * <p>
 * The equation we will use is:
 * <pre>{@code
 * u(t) = onPower     if e(t) > hysteresis
 * u(t) = offPower    if e(t) < -hysteresis
 * u(t) = u(t-1)      otherwise (starts on)
 * }</pre>
 * where e(t) = r(t) - y(t), r(t) is the setpoint and y(t) is the measured value. The hysteresis
 * (also known as deadband or differential gap) is the half-width of the band around the setpoint
 * where the previous state is kept, avoiding rapid switching caused by sensor noise.
 * <p>
 * The feedforward set with {@link #setOpenF(double)} is added to u(t) with the sign of the
 * setpoint, not of the error, so the output never drops below {@code offPower}. Use
 * {@link #setMaxOutput(double)} to limit {@code onPower + f}.
 *
 * @see Controller
 * @see BangBangPIDFController
 *
 * @author Waqued - FTC 21036
 * @author Miguel - FTC 21036
 */
public class BangBangController extends Controller {
    private double onPower = 1.0;
    private double offPower = 0.0;
    private double hysteresis = 0.0;

    private double feedforward = 0.0;

    private boolean isOn = true;

    /**
     * Constructs a bang-bang controller with onPower = 1, offPower = 0 and no hysteresis.
     */
    public BangBangController() {
    }

    /**
     * Constructs a bang-bang controller with custom output levels and hysteresis.
     *
     * @param onPower output while the measurement is below the setpoint
     * @param offPower output while the measurement is above the setpoint
     * @param hysteresis half-width of the band where the previous state is kept, in the same unit
     *                   as the setpoint
     */
    public BangBangController(double onPower, double offPower, double hysteresis) {
        this.onPower = onPower;
        this.offPower = offPower;
        this.hysteresis = Math.abs(hysteresis);
    }

    @Override
    public void reset() {
        super.reset();
        isOn = true;
    }

    @Override
    protected double calculateOutput(double pv) {
        prevErrorVal = errorVal_p;

        double currentTimeStamp = (double) System.nanoTime() / 1E9;
        if (lastTimeStamp == 0) lastTimeStamp = currentTimeStamp;
        period = currentTimeStamp - lastTimeStamp;
        lastTimeStamp = currentTimeStamp;

        measuredValue = pv;
        errorVal_p = setPoint - pv;

        if (Math.abs(period) > 1E-6) {
            errorVal_v = (errorVal_p - prevErrorVal) / period;
        } else {
            errorVal_v = 0;
        }

        if (errorVal_p > hysteresis) {
            isOn = true;
        } else if (errorVal_p < -hysteresis) {
            isOn = false;
        }
        // Inside the hysteresis the previous state is kept

        return isOn ? onPower : offPower;
    }

    /**
     * Calculates the control value, u(t), adding the feedforward and following the minimum and
     * maximum output unless the controller is {@link #atSetPoint()}.
     *
     * @param pv the given measured value
     * @return the value produced by u(t)
     */
    @Override
    public double calculate(double pv) {
        double output = calculateOutput(pv) + Math.signum(setPoint) * feedforward;

        if (atSetPoint()) {
            return output;
        }

        return MathUtils.clamp(Math.abs(output), getMinOutput(), getMaxOutput()) * Math.signum(output);
    }

    /**
     * Sets the feedforward that holds the mechanism at the setpoint, so the bang-bang only has to
     * reject disturbances. It is added with the sign of the setpoint, not of the error.
     *
     * @param f the feedforward term
     * @return this object for chaining purposes
     */
    @Override
    public BangBangController setOpenF(double f) {
        this.feedforward = f;
        return this;
    }

    /**
     * Sets the output used while the measurement is below the setpoint.
     *
     * @param onPower the output
     * @return this object for chaining purposes
     */
    public BangBangController setOnPower(double onPower) {
        this.onPower = onPower;
        return this;
    }

    /**
     * Gets the output used while the measurement is below the setpoint.
     *
     * @return the on output
     */
    public double getOnPower() {
        return onPower;
    }

    /**
     * Sets the output used while the measurement is above the setpoint.
     *
     * @param offPower the output
     * @return this object for chaining purposes
     */
    public BangBangController setOffPower(double offPower) {
        this.offPower = offPower;
        return this;
    }

    /**
     * Gets the output used while the measurement is above the setpoint.
     *
     * @return the off output
     */
    public double getOffPower() {
        return offPower;
    }

    /**
     * Sets the half-width of the band around the setpoint where the previous state is kept.
     *
     * @param hysteresis the half-width of the band, in the same unit as the setpoint
     * @return this object for chaining purposes
     */
    public BangBangController setHysteresis(double hysteresis) {
        this.hysteresis = Math.abs(hysteresis);
        return this;
    }

    /**
     * Gets the half-width of the band around the setpoint where the previous state is kept.
     *
     * @return the hysteresis
     */
    public double getHysteresis() {
        return hysteresis;
    }

    /**
     * Gets whether the controller is currently in the on state.
     *
     * @return true if the controller is on
     */
    public boolean isOn() {
        return isOn;
    }
}
