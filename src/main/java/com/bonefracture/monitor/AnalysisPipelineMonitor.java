package com.bonefracture.monitor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

// MOP monitor for one analysis: the steps must follow
//   convert validate preprocess+ detect+ save
// as a finite state machine. Each run gets its own Trace (the monitor is parametric on the run).
public class AnalysisPipelineMonitor extends Monitor {

    public enum Step { CONVERT, VALIDATE, PREPROCESS, DETECT, SAVE }

    enum Phase { START, CONVERTED, VALIDATED, PREPROCESSED, DETECTED, SAVED, INVALID, BROKEN }

    // the state of one analysis; only the thread running it touches it
    public static final class Trace {
        private Phase phase = Phase.START;
        private final List<Step> steps = new ArrayList<>();

        public List<Step> steps() { return List.copyOf(steps); }
    }

    private static final Logger LOG = Logger.getLogger(AnalysisPipelineMonitor.class.getName());

    private final AtomicLong aborted = new AtomicLong();
    private volatile String lastViolation;

    public AnalysisPipelineMonitor() {
        super("analysis-pipeline");
    }

    public Trace start() {
        return new Trace();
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
        return true;
    }

    // validate() answered false: the facade must stop here
    public void invalid(Trace trace) {
        if (trace.phase == Phase.CONVERTED) {
            trace.steps.add(Step.VALIDATE);
            trace.phase = Phase.INVALID;
        } else {
            event(trace, Step.VALIDATE);
        }
    }

    // the analysis returned normally
    public void finish(Trace trace) {
        if (trace.phase == Phase.SAVED) {
            validation();
        } else if (trace.phase != Phase.BROKEN) {
            broken(trace, "analysis ended without SAVE after " + trace.phase.name().toLowerCase());
        }
    }

    // the analysis threw (invalid image, no main model...): nothing to check
    public void abort(Trace trace) {
        if (trace.phase != Phase.BROKEN) {
            aborted.incrementAndGet();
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
        violation();
        LOG.warning("analysis pipeline violated: " + lastViolation);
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
