package com.bonefracture.monitor;

import com.bonefracture.monitor.AnalysisPipelineMonitor.Step;
import com.bonefracture.monitor.AnalysisPipelineMonitor.Trace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// the order of the analysis steps: convert -> validate -> preprocess+ -> detect+ -> save
class AnalysisPipelineMonitorTest {

    private AnalysisPipelineMonitor monitor;

    @BeforeEach
    void setUp() {
        monitor = new AnalysisPipelineMonitor();
        monitor.reset();
    }

    private Trace run(Step... steps) {
        Trace trace = monitor.start();
        for (Step step : steps) {
            monitor.event(trace, step);
        }
        return trace;
    }

    @Test
    void stepsInOrderEndingWithSaveAreAValidation() {
        Trace trace = run(Step.CONVERT, Step.VALIDATE, Step.PREPROCESS, Step.PREPROCESS, Step.DETECT, Step.SAVE);

        monitor.finish(trace);

        assertEquals(1, monitor.getValidations());
        assertEquals(0, monitor.getViolations());
        assertEquals(MonitorState.OK, monitor.getState());
    }

    @Test
    void severalModelsMayDetectOneAfterAnother() {
        Trace trace = run(Step.CONVERT, Step.VALIDATE, Step.PREPROCESS, Step.DETECT, Step.DETECT, Step.DETECT, Step.SAVE);

        monitor.finish(trace);

        assertEquals(1, monitor.getValidations());
    }

    @Test
    void detectionBeforePreprocessingIsAViolation() {
        Trace trace = run(Step.CONVERT, Step.VALIDATE);

        assertFalse(monitor.event(trace, Step.DETECT));
        assertEquals(1, monitor.getViolations());
        assertEquals(MonitorState.VIOLATED, monitor.getState());
        assertTrue(monitor.getLastViolation().contains("DETECT"));
    }

    @Test
    void savingWithoutAnyDetectionIsAViolation() {
        Trace trace = run(Step.CONVERT, Step.VALIDATE, Step.PREPROCESS);

        assertFalse(monitor.event(trace, Step.SAVE));
        assertEquals(1, monitor.getViolations());
    }

    @Test
    void nothingMayRunAfterAFailedValidation() {
        Trace trace = run(Step.CONVERT);
        monitor.invalid(trace);

        assertFalse(monitor.event(trace, Step.PREPROCESS));
        assertEquals(1, monitor.getViolations());
    }

    @Test
    void anAnalysisThatEndsBeforeSavingIsAViolation() {
        Trace trace = run(Step.CONVERT, Step.VALIDATE, Step.PREPROCESS, Step.DETECT);

        monitor.finish(trace);

        assertEquals(0, monitor.getValidations());
        assertEquals(1, monitor.getViolations());
        assertTrue(monitor.getLastViolation().contains("SAVE"));
    }

    @Test
    void anAbortedAnalysisIsNeitherValidNorAViolation() {
        Trace trace = run(Step.CONVERT);
        monitor.invalid(trace);

        monitor.abort(trace);

        assertEquals(0, monitor.getValidations());
        assertEquals(0, monitor.getViolations());
        assertEquals(1, monitor.getAborted());
    }

    @Test
    void aViolatedTraceIsCountedOnlyOnce() {
        Trace trace = run(Step.CONVERT, Step.DETECT);

        monitor.event(trace, Step.SAVE);
        monitor.finish(trace);

        assertEquals(1, monitor.getViolations());
    }

    @Test
    void resetClearsTheCountersAndTheState() {
        monitor.finish(run(Step.CONVERT, Step.DETECT));

        monitor.reset();

        assertEquals(0, monitor.getViolations());
        assertEquals(0, monitor.getAborted());
        assertEquals(MonitorState.OK, monitor.getState());
    }
}
