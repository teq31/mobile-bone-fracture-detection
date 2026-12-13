package com.bonefracture.monitor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MonitorTest {

    private static class TestMonitor extends Monitor {
        TestMonitor() {
            super("test");
        }

        void ok() {
            validation();
        }

        void bad() {
            violation();
        }
    }

    @Test
    void countsValidationsAndKeepsStateOk() {
        TestMonitor monitor = new TestMonitor();
        monitor.ok();
        monitor.ok();

        assertEquals(2, monitor.getValidations());
        assertEquals(0, monitor.getViolations());
        assertEquals(MonitorState.OK, monitor.getState());
    }

    @Test
    void aViolationMovesTheStateToViolated() {
        TestMonitor monitor = new TestMonitor();
        monitor.ok();
        monitor.bad();

        assertEquals(1, monitor.getValidations());
        assertEquals(1, monitor.getViolations());
        assertEquals(MonitorState.VIOLATED, monitor.getState());
    }

    @Test
    void resetClearsCountsAndState() {
        TestMonitor monitor = new TestMonitor();
        monitor.bad();
        monitor.reset();

        assertEquals(0, monitor.getValidations());
        assertEquals(0, monitor.getViolations());
        assertEquals(MonitorState.OK, monitor.getState());
    }

    @Test
    void statusReflectsTheCounters() {
        TestMonitor monitor = new TestMonitor();
        monitor.ok();
        monitor.bad();

        MonitorStatus status = monitor.status();
        assertEquals("test", status.name());
        assertEquals(1, status.validations());
        assertEquals(1, status.violations());
        assertEquals(MonitorState.VIOLATED, status.state());
    }
}
