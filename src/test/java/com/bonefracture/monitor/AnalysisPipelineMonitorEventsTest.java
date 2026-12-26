package com.bonefracture.monitor;

import com.bonefracture.monitor.AnalysisPipelineMonitor.Step;
import com.bonefracture.monitor.AnalysisPipelineMonitor.Trace;
import com.bonefracture.monitor.MonitorEvent.Kind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// what the pipeline monitor writes to the log for one analysis
class AnalysisPipelineMonitorEventsTest {

    private AnalysisPipelineMonitor monitor;

    @BeforeEach
    void setUp() {
        monitor = new AnalysisPipelineMonitor();
        MonitorEventLog.clear();
    }

    // oldest first, only this monitor's events
    private List<MonitorEvent> events() {
        List<MonitorEvent> recent = new java.util.ArrayList<>(MonitorEventLog.recent());
        java.util.Collections.reverse(recent);
        return recent.stream().filter(e -> e.monitor().equals("analysis-pipeline")).toList();
    }

    @Test
    void everyStepIsObservedAndTheRunEndsWithAValidation() {
        Trace trace = monitor.start();
        for (Step step : List.of(Step.CONVERT, Step.VALIDATE, Step.PREPROCESS, Step.DETECT, Step.SAVE)) {
            monitor.event(trace, step);
        }
        monitor.finish(trace);

        List<MonitorEvent> events = events();
        assertEquals(6, events.size());
        assertEquals(Kind.OBSERVED, events.get(0).kind());
        assertEquals("run=" + trace.id() + " CONVERT", events.get(0).detail());
        assertEquals(Kind.VALIDATION, events.get(5).kind());
        assertEquals("run=" + trace.id() + " CONVERT>VALIDATE>PREPROCESS>DETECT>SAVE", events.get(5).detail());
    }

    @Test
    void eachRunHasItsOwnNumber() {
        Trace first = monitor.start();
        Trace second = monitor.start();

        assertTrue(second.id() > first.id());
    }

    @Test
    void aStepOutOfOrderIsLoggedAsAViolationWithItsRun() {
        Trace trace = monitor.start();
        monitor.event(trace, Step.CONVERT);
        monitor.event(trace, Step.DETECT);

        MonitorEvent last = events().get(events().size() - 1);
        assertEquals(Kind.VIOLATION, last.kind());
        assertTrue(last.detail().startsWith("run=" + trace.id() + " DETECT not allowed after converted"),
                last.detail());
    }

    @Test
    void anAnalysisThatStopsHalfwayIsLoggedAsAborted() {
        Trace trace = monitor.start();
        monitor.event(trace, Step.CONVERT);
        monitor.abort(trace);

        MonitorEvent last = events().get(events().size() - 1);
        assertEquals(Kind.ABORTED, last.kind());
        assertEquals("run=" + trace.id() + " stopped after CONVERT", last.detail());
    }
}
