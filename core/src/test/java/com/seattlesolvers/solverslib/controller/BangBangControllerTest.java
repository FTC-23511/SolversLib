package com.seattlesolvers.solverslib.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

public class BangBangControllerTest {
    private static final double EPS = 1e-9;

    private BangBangController m_controller;

    @Before
    public void setUp() {
        m_controller = new BangBangController();
        m_controller.setTolerance(0); // never atSetPoint, so clamping always applies
    }

    @Test
    public void defaultValuesTest() {
        assertEquals(1.0, m_controller.getOnPower(), EPS);
        assertEquals(0.0, m_controller.getOffPower(), EPS);
        assertEquals(0.0, m_controller.getHysteresis(), EPS);
        assertTrue(m_controller.isOn());
    }

    @Test
    public void constructorTest() {
        BangBangController controller = new BangBangController(0.8, 0.1, -5);
        assertEquals(0.8, controller.getOnPower(), EPS);
        assertEquals(0.1, controller.getOffPower(), EPS);
        assertEquals(5, controller.getHysteresis(), EPS); // stored as absolute value
        assertTrue(controller.isOn());
    }

    @Test
    public void belowSetPointIsOnTest() {
        m_controller.setSetPoint(100);
        assertEquals(1.0, m_controller.calculate(50), EPS);
        assertTrue(m_controller.isOn());
        assertEquals(50, m_controller.getPositionError(), EPS);
    }

    @Test
    public void aboveSetPointIsOffTest() {
        m_controller.setSetPoint(100);
        assertEquals(0.0, m_controller.calculate(150), EPS);
        assertFalse(m_controller.isOn());
        assertEquals(-50, m_controller.getPositionError(), EPS);
    }

    @Test
    public void customPowersTest() {
        m_controller.setOnPower(0.7).setOffPower(0.2);
        m_controller.setSetPoint(100);

        assertEquals(0.7, m_controller.calculate(0), EPS);
        assertEquals(0.2, m_controller.calculate(200), EPS);
    }

    @Test
    public void calculateWithSetPointTest() {
        assertEquals(1.0, m_controller.calculate(0, 100), EPS);
        assertEquals(100, m_controller.getSetPoint(), EPS);
        assertEquals(0.0, m_controller.calculate(200, 100), EPS);
    }

    @Test
    public void exactlyAtSetPointKeepsStateTest() {
        m_controller.setSetPoint(100);

        // starts on, error == 0 keeps it on
        assertEquals(1.0, m_controller.calculate(100), EPS);
        assertTrue(m_controller.isOn());

        // turn off, error == 0 keeps it off
        m_controller.calculate(101);
        assertFalse(m_controller.isOn());
        assertEquals(0.0, m_controller.calculate(100), EPS);
        assertFalse(m_controller.isOn());
    }

    @Test
    public void hysteresisTest() {
        m_controller.setHysteresis(5);
        m_controller.setSetPoint(100);

        // starts on inside the band
        assertEquals(1.0, m_controller.calculate(97), EPS);
        assertTrue(m_controller.isOn());

        // above setpoint but inside the band: still on
        assertEquals(1.0, m_controller.calculate(103), EPS);
        assertTrue(m_controller.isOn());

        // error exactly at -hysteresis: still on (strict comparison)
        assertEquals(1.0, m_controller.calculate(105), EPS);
        assertTrue(m_controller.isOn());

        // past the band: turns off
        assertEquals(0.0, m_controller.calculate(106), EPS);
        assertFalse(m_controller.isOn());

        // back inside the band, below setpoint: still off
        assertEquals(0.0, m_controller.calculate(97), EPS);
        assertEquals(0.0, m_controller.calculate(95), EPS);
        assertFalse(m_controller.isOn());

        // past the band below: turns on
        assertEquals(1.0, m_controller.calculate(94), EPS);
        assertTrue(m_controller.isOn());
    }

    @Test
    public void negativeHysteresisIsAbsoluteTest() {
        m_controller.setHysteresis(-3);
        assertEquals(3, m_controller.getHysteresis(), EPS);
    }

    @Test
    public void resetTurnsOnTest() {
        m_controller.setHysteresis(5);
        m_controller.setSetPoint(100);

        m_controller.calculate(200);
        assertFalse(m_controller.isOn());

        m_controller.reset();
        assertTrue(m_controller.isOn());
        // inside the band, so the reset state is kept
        assertEquals(1.0, m_controller.calculate(102), EPS);
    }

    @Test
    public void feedforwardFollowsSetPointSignTest() {
        m_controller.setOpenF(0.2);
        m_controller.setSetPoint(100);

        // on: onPower + f
        assertEquals(1.2, m_controller.calculate(0), EPS);
        // off: offPower + f, even though the error is negative
        assertEquals(0.2, m_controller.calculate(200), EPS);
    }

    @Test
    public void feedforwardNegativeSetPointTest() {
        m_controller.setOpenF(0.2);
        m_controller.setOnPower(0).setOffPower(-1);
        m_controller.setSetPoint(-100);

        // measurement above the (negative) setpoint: off, -1 - 0.2
        assertEquals(-1.2, m_controller.calculate(0), EPS);
        // measurement below the setpoint: on, 0 - 0.2
        assertEquals(-0.2, m_controller.calculate(-200), EPS);
    }

    @Test
    public void feedforwardZeroSetPointTest() {
        m_controller.setOpenF(0.2);
        m_controller.setSetPoint(0);

        // signum(0) == 0, so no feedforward is added
        assertEquals(1.0, m_controller.calculate(-10), EPS);
        assertEquals(0.0, m_controller.calculate(10), EPS);
    }

    @Test
    public void maxOutputTest() {
        m_controller.setOpenF(0.3);
        m_controller.setMaxOutput(1.0);
        m_controller.setSetPoint(100);

        assertEquals(1.0, m_controller.calculate(0), EPS);
    }

    @Test
    public void minOutputTest() {
        m_controller.setOnPower(0.05);
        m_controller.setMinOutput(0.1);
        m_controller.setSetPoint(100);

        assertEquals(0.1, m_controller.calculate(0), EPS);
    }

    @Test
    public void atSetPointSkipsClampTest() {
        m_controller.setTolerance(1);
        m_controller.setMaxOutput(0.5);
        m_controller.setSetPoint(100);

        // not at setpoint: clamped
        assertEquals(0.5, m_controller.calculate(0), EPS);

        // at setpoint (|error| < tolerance): raw on output
        assertEquals(1.0, m_controller.calculate(99.5), EPS);
        assertTrue(m_controller.atSetPoint());
    }

    @Test
    public void setOpenFReturnsThisTest() {
        assertSame(m_controller, m_controller.setOpenF(0.1));
        assertSame(m_controller, m_controller.setOnPower(1));
        assertSame(m_controller, m_controller.setOffPower(0));
        assertSame(m_controller, m_controller.setHysteresis(1));
    }

    @Test
    public void flywheelSimulationTest() {
        // simple first-order flywheel: v += (k * u - drag * v) * dt
        m_controller.setHysteresis(10);
        m_controller.setSetPoint(1000);

        double velocity = 0;
        double maxVelocity = Double.NEGATIVE_INFINITY;
        double minVelocity = Double.POSITIVE_INFINITY;

        for (int i = 0; i < 5000; i++) {
            double power = m_controller.calculate(velocity);
            velocity += (3000 * power - velocity) * 0.001;

            if (i > 2000) { // after spin-up
                maxVelocity = Math.max(maxVelocity, velocity);
                minVelocity = Math.min(minVelocity, velocity);
            }
        }

        // stays close to the setpoint, oscillating around the hysteresis band
        assertTrue("max velocity " + maxVelocity, maxVelocity < 1015);
        assertTrue("min velocity " + minVelocity, minVelocity > 985);
    }
}
