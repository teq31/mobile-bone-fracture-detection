package com.bonefracture.monitor;

import com.bonefracture.monitor.MonitorEvent.Kind;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// every event a monitor sees goes to the log as a "[MOP] ..." line, and the last 100 are kept for the app
class MonitorEventLogTest {

    private final List<LogRecord> logged = new ArrayList<>();
    private final Handler capture = new Handler() {
        @Override
        public void publish(LogRecord record) {
            logged.add(record);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeEach
    void setUp() {
        MonitorEventLog.clear();
        Logger.getLogger(MonitorEventLog.LOGGER_NAME).addHandler(capture);
    }

    @AfterEach
    void tearDown() {
        Logger.getLogger(MonitorEventLog.LOGGER_NAME).removeHandler(capture);
    }

    private static MonitorEvent event(Kind kind, String detail) {
        return new MonitorEvent(Instant.now(), "analysis-pipeline", kind, detail);
    }

    @Test
    void anEventIsLoggedWithTheMopPrefix() {
        MonitorEventLog.record(event(Kind.VALIDATION, "run=7 CONVERT>VALIDATE>PREPROCESS>DETECT>SAVE"));

        assertEquals(1, logged.size());
        assertEquals("[MOP] analysis-pipeline VALIDATION run=7 CONVERT>VALIDATE>PREPROCESS>DETECT>SAVE",
                logged.get(0).getMessage());
        assertEquals(Level.INFO, logged.get(0).getLevel());
    }

    @Test
    void aViolationIsLoggedAsAWarning() {
        MonitorEventLog.record(event(Kind.VIOLATION, "run=3 DETECT not allowed after converted"));

        assertEquals(Level.WARNING, logged.get(0).getLevel());
    }

    @Test
    void anEventWithoutDetailHasNoTrailingSpace() {
        assertEquals("[MOP] analysis-access VALIDATION",
                new MonitorEvent(Instant.now(), "analysis-access", Kind.VALIDATION, "").logLine());
    }

    @Test
    void theNewestEventComesFirst() {
        MonitorEventLog.record(event(Kind.OBSERVED, "run=1 CONVERT"));
        MonitorEventLog.record(event(Kind.OBSERVED, "run=1 VALIDATE"));

        List<MonitorEvent> recent = MonitorEventLog.recent();

        assertEquals("run=1 VALIDATE", recent.get(0).detail());
        assertEquals("run=1 CONVERT", recent.get(1).detail());
    }

    @Test
    void onlyTheLastHundredEventsAreKept() {
        for (int i = 1; i <= 130; i++) {
            MonitorEventLog.record(event(Kind.OBSERVED, "run=" + i));
        }

        List<MonitorEvent> recent = MonitorEventLog.recent();

        assertEquals(MonitorEventLog.CAPACITY, recent.size());
        assertEquals("run=130", recent.get(0).detail());
        assertEquals("run=31", recent.get(recent.size() - 1).detail());
    }

    @Test
    void resettingTheMonitorsClearsTheEvents() {
        MonitorEventLog.record(event(Kind.OBSERVED, "run=1 CONVERT"));

        MonitorRegistry.reset();

        assertTrue(MonitorEventLog.recent().isEmpty());
    }
}
