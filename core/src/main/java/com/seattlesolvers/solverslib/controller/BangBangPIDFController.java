package com.seattlesolvers.solverslib.controller;

import com.qualcomm.robotcore.hardware.PIDFCoefficients;
import com.seattlesolvers.solverslib.util.MathUtils;

/**
 * A hybrid bang-bang + PIDF controller (based off the PIDF controller). The bang-bang brings the
 * measurement to the setpoint as fast as possible while the error is large, and the PIDF takes
 * over for fine control once the error is within the threshold. Set the motor to FLOAT (coast)
 * zero power behavior, otherwise braking fights the controller.
 * <p>
 * The equation we will use is:
 * <pre>{@code
 * u(t) = bangBang(t)                                                    if |e(t)| > threshold
 * u(t) = kP * e(t) + kI * int(0,t)[e(t')dt'] + kD * e'(t) + kF * r(t)   otherwise
 * }</pre>
 * where e(t) = r(t) - y(t), r(t) is the setpoint, y(t) is the measured value and bangBang(t) is
 * the output of {@link BangBangController}, with its onPower, offPower and hysteresis. A threshold
 * of 0 gives pure bang-bang, and a very large threshold gives pure PIDF. The threshold and the
 * hysteresis are in the same unit as the setpoint.
 * <p>
 * The PIDF keeps running during the bang-bang stage and its integral is cleared, so there is no
 * derivative spike or integral windup when it takes over. The feedforward set with
 * {@link #setOpenF(double)} follows the sign of the error in the PIDF stage, and the sign of the
 * setpoint in the bang-bang stage, so the output never drops below {@code offPower}.
 *
 * @see PIDFController
 * @see BangBangController
 *
 * @author Waqued - FTC 21036
 * @author Miguel - FTC 21036
 */
public class BangBangPIDFController extends PIDFController {
    private double threshold;
    private double onPower = 1.0;
    private double offPower = 0.0;
    private double hysteresis = 0.0;

    private double feedforward = 0.0;

    private boolean isOn = true;
    private boolean usingPid = false;

    /**
     * Constructs a hybrid controller with the given PIDF gains.
     *
     * @param threshold error magnitude at or below which the PIDF takes over
     */
    public BangBangPIDFController(double kp, double ki, double kd, double kf, double threshold) {
        super(kp, ki, kd, kf);
        this.threshold = threshold;
    }

    /**
     * Constructs a hybrid controller with PIDFCoefficients.
     *
     * @param threshold error magnitude at or below which the PIDF takes over
     */
    public BangBangPIDFController(PIDFCoefficients coefficients, double threshold) {
        super(coefficients);
        this.threshold = threshold;
    }

    /**
     * This is the full constructor for the hybrid controller.
     *
     * @param sp the setpoint of the control loop
     * @param pv the measured value of the control loop
     * @param threshold error magnitude at or below which the PIDF takes over
     */
    public BangBangPIDFController(double kp, double ki, double kd, double kf, double sp, double pv, double threshold) {
        super(kp, ki, kd, kf, sp, pv);
        this.threshold = threshold;
    }

    @Override
    public void reset() {
        super.reset();
        isOn = true;
        usingPid = false;
    }

    @Override
    protected double calculateOutput(double pv) {
        // Always runs the PIDF so the error, period and timestamps stay up to date
        double pidOutput = super.calculateOutput(pv);
        double error = getPositionError();

        if (threshold > 0 && Math.abs(error) <= threshold) {
            usingPid = true;
            return pidOutput;
        }

        usingPid = false;
        clearTotalError(); // avoids integral windup while the bang-bang is in control

        if (error > hysteresis) {
            isOn = true;
        } else if (error < -hysteresis) {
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
        double output = calculateOutput(pv);
        double feedforwardSign = usingPid ? Math.signum(getPositionError()) : Math.signum(getSetPoint());
        output += feedforwardSign * feedforward;

        if (atSetPoint()) {
            return output;
        }

        return MathUtils.clamp(Math.abs(output), getMinOutput(), getMaxOutput()) * Math.signum(output);
    }

    /**
     * Sets the open-loop feedforward added to the output. It follows the sign of the error in the
     * PIDF stage, and the sign of the setpoint in the bang-bang stage.
     *
     * @param f the feedforward term
     * @return this object for chaining purposes
     */
    @Override
    public BangBangPIDFController setOpenF(double f) {
        this.feedforward = f;
        return this;
    }

    /**
     * Sets the error magnitude at or below which the PIDF takes over.
     *
     * @param threshold the threshold
     * @return this object for chaining purposes
     */
    public BangBangPIDFController setThreshold(double threshold) {
        this.threshold = threshold;
        return this;
    }

    /**
     * Gets the error magnitude at or below which the PIDF takes over.
     *
     * @return the threshold
     */
    public double getThreshold() {
        return threshold;
    }

    /**
     * Sets the output used while the bang-bang is on, that is, below the setpoint.
     *
     * @param onPower the output
     * @return this object for chaining purposes
     */
    public BangBangPIDFController setOnPower(double onPower) {
        this.onPower = onPower;
        return this;
    }

    /**
     * Gets the output used while the bang-bang is on.
     *
     * @return the on output
     */
    public double getOnPower() {
        return onPower;
    }

    /**
     * Sets the output used while the bang-bang is off, that is, above the setpoint.
     *
     * @param offPower the output
     * @return this object for chaining purposes
     */
    public BangBangPIDFController setOffPower(double offPower) {
        this.offPower = offPower;
        return this;
    }

    /**
     * Gets the output used while the bang-bang is off.
     *
     * @return the off output
     */
    public double getOffPower() {
        return offPower;
    }

    /**
     * Sets the half-width of the band around the setpoint where the bang-bang keeps its
     * previous state.
     *
     * @param hysteresis the half-width of the band
     * @return this object for chaining purposes
     */
    public BangBangPIDFController setHysteresis(double hysteresis) {
        this.hysteresis = Math.abs(hysteresis);
        return this;
    }

    /**
     * Gets the half-width of the band around the setpoint where the bang-bang keeps its
     * previous state.
     *
     * @return the hysteresis
     */
    public double getHysteresis() {
        return hysteresis;
    }

    /**
     * Gets whether the PIDF is in control right now.
     *
     * @return true if the PIDF is active, false if the bang-bang is active
     */
    public boolean isUsingPid() {
        return usingPid;
    }
}
