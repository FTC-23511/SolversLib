package com.seattlesolvers.solverslib.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.PIDFCoefficients;

import org.junit.Before;
import org.junit.Test;

public class BangBangPIDFControllerTest {
    private static final double EPS = 1e-9;

    private BangBangPIDFController m_controller;

    @Before
    public void setUp() {
        // P only, so outputs are deterministic (no dependency on the loop period)
        m_controller = new BangBangPIDFController(0.01, 0, 0, 0, 10);
        m_controller.setTolerance(0); // never atSetPoint, so clamping always applies
    }

    @Test
    public void defaultValuesTest() {
        assertEquals(10, m_controller.getThreshold(), EPS);
        assertEquals(1.0, m_controller.getOnPower(), EPS);
        assertEquals(0.0, m_controller.getOffPower(), EPS);
        assertEquals(0.0, m_controller.getHysteresis(), EPS);
        assertFalse(m_controller.isUsingPid());
    }

    @Test
    public void coefficientsConstructorTest() {
        BangBangPIDFController controller =
                new BangBangPIDFController(new PIDFCoefficients(1, 2, 3, 4), 7);
        double[] coeffs = controller.getCoefficients();
        assertEquals(1, coeffs[0], EPS);
        assertEquals(2, coeffs[1], EPS);
        assertEquals(3, coeffs[2], EPS);
        assertEquals(4, coeffs[3], EPS);
        assertEquals(7, controller.getThreshold(), EPS);
    }

    @Test
    public void fullConstructorTest() {
        BangBangPIDFController controller = new BangBangPIDFController(0.01, 0, 0, 0, 100, 95, 10);
        controller.setTolerance(0);
        assertEquals(100, controller.getSetPoint(), EPS);
        assertEquals(5, controller.getPositionError(), EPS);

        // inside the threshold: PID, 0.01 * 5
        assertEquals(0.05, controller.calculate(95), EPS);
        assertTrue(controller.isUsingPid());
    }

    @Test
    public void bangBangBelowSetPointTest() {
        m_controller.setSetPoint(100);
        assertEquals(1.0, m_controller.calculate(0), EPS);
        assertFalse(m_controller.isUsingPid());
    }

    @Test
    public void bangBangAboveSetPointTest() {
        m_controller.setSetPoint(100);
        assertEquals(0.0, m_controller.calculate(200), EPS);
        assertFalse(m_controller.isUsingPid());
    }

    @Test
    public void pidInsideThresholdTest() {
        m_controller.setSetPoint(100);

        assertEquals(0.05, m_controller.calculate(95), EPS);
        assertTrue(m_controller.isUsingPid());

        assertEquals(-0.05, m_controller.calculate(105), EPS);
        assertTrue(m_controller.isUsingPid());
    }

    @Test
    public void thresholdBoundaryTest() {
        m_controller.setSetPoint(100);

        // |error| == threshold: PID takes over
        assertEquals(0.1, m_controller.calculate(90), EPS);
        assertTrue(m_controller.isUsingPid());

        // just outside: bang-bang
        assertEquals(1.0, m_controller.calculate(89.9), EPS);
        assertFalse(m_controller.isUsingPid());
    }

    @Test
    public void switchesBetweenStagesTest() {
        m_controller.setSetPoint(100);

        assertEquals(1.0, m_controller.calculate(0), EPS);
        assertFalse(m_controller.isUsingPid());

        assertEquals(0.02, m_controller.calculate(98), EPS);
        assertTrue(m_controller.isUsingPid());

        assertEquals(0.0, m_controller.calculate(150), EPS);
        assertFalse(m_controller.isUsingPid());
    }

    @Test
    public void zeroThresholdIsPureBangBangTest() {
        m_controller.setThreshold(0);
        m_controller.setSetPoint(100);

        assertEquals(1.0, m_controller.calculate(99.99), EPS);
        assertFalse(m_controller.isUsingPid());
        assertEquals(0.0, m_controller.calculate(100.01), EPS);
        assertFalse(m_controller.isUsingPid());
    }

    @Test
    public void hugeThresholdIsPurePidTest() {
        m_controller.setThreshold(Double.MAX_VALUE);
        m_controller.setSetPoint(100);

        assertEquals(1.0, m_controller.calculate(0), EPS); // 0.01 * 100
        assertTrue(m_controller.isUsingPid());
        assertEquals(-1.0, m_controller.calculate(200), EPS);
        assertTrue(m_controller.isUsingPid());
    }

    @Test
    public void kFInPidStageTest() {
        BangBangPIDFController controller = new BangBangPIDFController(0, 0, 0, 0.001, 10);
        controller.setTolerance(0);
        controller.setSetPoint(1000);

        // PID stage: kF * setpoint
        assertEquals(1.0, controller.calculate(995), EPS);
        assertTrue(controller.isUsingPid());

        // bang-bang stage ignores kF
        assertEquals(0.0, controller.calculate(1100), EPS);
        assertFalse(controller.isUsingPid());
    }

    @Test
    public void customPowersTest() {
        m_controller.setOnPower(0.8).setOffPower(0.1);
        m_controller.setSetPoint(100);

        assertEquals(0.8, m_controller.calculate(0), EPS);
        assertEquals(0.1, m_controller.calculate(200), EPS);
    }

    @Test
    public void hysteresisTest() {
        m_controller.setHysteresis(20);
        m_controller.setSetPoint(100);

        // outside threshold but inside hysteresis: starts on
        assertEquals(1.0, m_controller.calculate(85), EPS);
        assertEquals(1.0, m_controller.calculate(115), EPS);

        // past the hysteresis: off
        assertEquals(0.0, m_controller.calculate(130), EPS);

        // back inside the hysteresis below setpoint: still off
        assertEquals(0.0, m_controller.calculate(85), EPS);

        // past the hysteresis below: on
        assertEquals(1.0, m_controller.calculate(70), EPS);
    }

    @Test
    public void negativeHysteresisIsAbsoluteTest() {
        m_controller.setHysteresis(-4);
        assertEquals(4, m_controller.getHysteresis(), EPS);
    }

    @Test
    public void integralClearedDuringBangBangTest() {
        BangBangPIDFController controller = new BangBangPIDFController(0, 1, 0, 0, 10);
        controller.setSetPoint(100);

        for (int i = 0; i < 10; i++) {
            controller.calculate(0);
            assertEquals(0, controller.totalError, EPS);
        }

        // the first PID cycle only integrates its own period
        controller.calculate(95);
        assertTrue(controller.isUsingPid());
        assertEquals(5 * controller.getPeriod(), controller.totalError, 1e-6);
    }

    @Test
    public void feedforwardInPidStageFollowsErrorTest() {
        m_controller.setOpenF(0.1);
        m_controller.setSetPoint(100);

        assertEquals(0.05 + 0.1, m_controller.calculate(95), EPS);
        assertEquals(-0.05 - 0.1, m_controller.calculate(105), EPS);
    }

    @Test
    public void feedforwardInBangBangStageFollowsSetPointTest() {
        m_controller.setOpenF(0.1);
        m_controller.setSetPoint(100);

        assertEquals(1.1, m_controller.calculate(0), EPS);
        // error is negative, but feedforward keeps the setpoint sign
        assertEquals(0.1, m_controller.calculate(200), EPS);
    }

    @Test
    public void maxOutputTest() {
        m_controller.setOpenF(0.5);
        m_controller.setMaxOutput(1.0);
        m_controller.setSetPoint(100);

        assertEquals(1.0, m_controller.calculate(0), EPS);
    }

    @Test
    public void atSetPointSkipsClampTest() {
        m_controller.setTolerance(1);
        m_controller.setOpenF(0.5);
        m_controller.setMaxOutput(0.1);
        m_controller.setSetPoint(100);

        // not at setpoint: clamped
        assertEquals(0.1, m_controller.calculate(95), EPS);

        // at setpoint: raw PID + feedforward, 0.01 * 0.5 + 0.5
        assertEquals(0.505, m_controller.calculate(99.5), EPS);
        assertTrue(m_controller.atSetPoint());
    }

    @Test
    public void resetTest() {
        m_controller.setHysteresis(50);
        m_controller.setSetPoint(100);

        m_controller.calculate(200);
        assertFalse(m_controller.isUsingPid());
        m_controller.calculate(95);
        assertTrue(m_controller.isUsingPid());

        // bang-bang is off from the 200 reading; reset turns it back on
        m_controller.reset();
        assertFalse(m_controller.isUsingPid());
        assertEquals(1.0, m_controller.calculate(130), EPS); // inside hysteresis
    }

    @Test
    public void settersReturnThisTest() {
        assertSame(m_controller, m_controller.setOpenF(0.1));
        assertSame(m_controller, m_controller.setThreshold(5));
        assertSame(m_controller, m_controller.setOnPower(1));
        assertSame(m_controller, m_controller.setOffPower(0));
        assertSame(m_controller, m_controller.setHysteresis(1));
        assertEquals(5, m_controller.getThreshold(), EPS);
    }

    @Test
    public void flywheelSimulationTest() {
        // first-order flywheel: v += (k * u - drag * v) * dt
        BangBangPIDFController controller = new BangBangPIDFController(0.002, 0, 0, 0.000333, 50);
        controller.setTolerance(0);
        controller.setSetPoint(1000);

        double velocity = 0;
        boolean usedBangBang = false;

        for (int i = 0; i < 10000; i++) {
            double power = controller.calculate(velocity);
            if (!controller.isUsingPid()) usedBangBang = true;
            velocity += (3000 * power - velocity) * 0.001;
        }

        assertTrue(usedBangBang);
        assertTrue(controller.isUsingPid());
        assertEquals(1000, velocity, 10);
    }
}
