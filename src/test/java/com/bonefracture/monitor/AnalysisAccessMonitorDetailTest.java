package com.bonefracture.monitor;

import com.bonefracture.audit.AuditLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalysisAccessMonitorDetailTest {

    private AnalysisAccessMonitor monitor;

    @BeforeEach
    void setUp() {
        monitor = new AnalysisAccessMonitor(new AuditLog());
        MonitorEventLog.clear();
    }

    @Test
    void allowedEvent_carriesRequesterAndAnalysis() {
        monitor.recordAllowed(5L, 12L);

        MonitorEvent event = MonitorEventLog.recent().get(0);
        assertEquals(MonitorEvent.Kind.VALIDATION, event.kind());
        assertEquals("[MOP] analysis-access VALIDATION requester=5 analysis=12", event.logLine());
    }

    @Test
    void deniedEvent_carriesRequesterAndAnalysis() {
        monitor.recordDenied(7L, 12L);

        MonitorEvent event = MonitorEventLog.recent().get(0);
        assertEquals(MonitorEvent.Kind.VIOLATION, event.kind());
        assertEquals("[MOP] analysis-access VIOLATION requester=7 analysis=12", event.logLine());
    }

    @Test
    void unknownRequesterIsLabelled() {
        monitor.recordDenied(null, 3L);

        MonitorEvent event = MonitorEventLog.recent().get(0);
        assertTrue(event.logLine().contains("requester=unknown"));
    }
}
