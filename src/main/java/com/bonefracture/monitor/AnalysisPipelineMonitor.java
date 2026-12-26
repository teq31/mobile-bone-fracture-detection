package com.bonefracture.monitor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

// MOP monitor for one analysis: the steps must follow
//   convert validate preprocess+ detect+ save
// as a finite state machine. Each run gets its own Trace (the monitor is parametric on the run).
public class AnalysisPipelineMonitor extends Monitor {

    public enum Step { CONVERT, VALIDATE, PREPROCESS, DETECT, SAVE }

    enum Phase { START, CONVERTED, VALIDATED, PREPROCESSED, DETECTED, SAVED, INVALID, BROKEN }

    // the state of one analysis; only the thread running it touches it
    public static final class Trace {
        private final long id;
        private Phase phase = Phase.START;
        private final List<Step> steps = new ArrayList<>();

        private Trace(long id) {
            this.id = id;
        }

        public long id() { return id; }

        public List<Step> steps() { return List.copyOf(steps); }

        // "run=<id> " in front of every logged event of this analysis
        private String tag() { return "run=" + id + " "; }
    }

    private final AtomicLong runs = new AtomicLong();
    private final AtomicLong aborted = new AtomicLong();
    private volatile String lastViolation;

    public AnalysisPipelineMonitor() {
        super("analysis-pipeline");
    }

    public Trace start() {
        return new Trace(runs.incrementAndGet());
    }

    // false = the step is not allowed here (a violation, counted once per run)
    public boolean event(Trace trace, Step step) {
        if (trace.phase == Phase.BROKEN) {
            return false;
        }
        trace.steps.add(step);
        Phase next = next(trace.phase, step);
        if (next == null) {
            broken(trace, step + " not allowed after " + trace.phase.name().toLowerCase());
            return false;
        }
        trace.phase = next;
        observed(trace.tag() + step);
        return true;
    }

    // validate() answered false: the facade must stop here
    public void invalid(Trace trace) {
        if (trace.phase == Phase.CONVERTED) {
            trace.steps.add(Step.VALIDATE);
            trace.phase = Phase.INVALID;
            observed(trace.tag() + "VALIDATE failed: the image is not valid");
        } else {
            event(trace, Step.VALIDATE);
        }
    }

    // the analysis returned normally
    public void finish(Trace trace) {
        if (trace.phase == Phase.SAVED) {
            validation(trace.tag() + path(trace));
        } else if (trace.phase != Phase.BROKEN) {
            broken(trace, "analysis ended without SAVE after " + trace.phase.name().toLowerCase());
        }
    }

    // the analysis threw (invalid image, no main model...): nothing to check
    public void abort(Trace trace) {
        if (trace.phase != Phase.BROKEN) {
            aborted.incrementAndGet();
            aborted(trace.tag() + "stopped after " + (trace.steps.isEmpty() ? "START" : path(trace)));
        }
    }

    public long getAborted() { return aborted.get(); }

    public String getLastViolation() { return lastViolation; }

    @Override
    public void reset() {
        super.reset();
        aborted.set(0);
        lastViolation = null;
    }

    private void broken(Trace trace, String why) {
        trace.phase = Phase.BROKEN;
        lastViolation = why + " (steps: " + trace.steps + ")";
        violation(trace.tag() + lastViolation);
    }

    private static String path(Trace trace) {
        return trace.steps.stream().map(Step::name).collect(Collectors.joining(">"));
    }

    private static Phase next(Phase phase, Step step) {
        return switch (phase) {
            case START -> step == Step.CONVERT ? Phase.CONVERTED : null;
            case CONVERTED -> step == Step.VALIDATE ? Phase.VALIDATED : null;
            case VALIDATED -> step == Step.PREPROCESS ? Phase.PREPROCESSED : null;
            case PREPROCESSED -> step == Step.PREPROCESS ? Phase.PREPROCESSED
                    : step == Step.DETECT ? Phase.DETECTED : null;
            case DETECTED -> step == Step.DETECT ? Phase.DETECTED
                    : step == Step.SAVE ? Phase.SAVED : null;
            case SAVED, INVALID, BROKEN -> null;
        };
    }
}
