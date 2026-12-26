package com.bonefracture.monitor;

import com.bonefracture.monitor.MonitorEvent.Kind;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

public abstract class Monitor {

    private final String name;
    private final AtomicLong validations = new AtomicLong();
    private final AtomicLong violations = new AtomicLong();
    private volatile MonitorState state = MonitorState.OK;

    protected Monitor(String name) {
        this.name = name;
    }

    // the actions of the monitor: each one is counted (validations, violations) and logged
    protected void observed(String detail) {
        log(Kind.OBSERVED, detail);
    }

    protected void validation() {
        validation("");
    }

    protected void validation(String detail) {
        validations.incrementAndGet();
        log(Kind.VALIDATION, detail);
    }

    protected void violation() {
        violation("");
    }

    protected void violation(String detail) {
        violations.incrementAndGet();
        state = MonitorState.VIOLATED;
        log(Kind.VIOLATION, detail);
    }

    protected void aborted(String detail) {
        log(Kind.ABORTED, detail);
    }

    private void log(Kind kind, String detail) {
        MonitorEventLog.record(new MonitorEvent(Instant.now(), name, kind, detail));
    }

    public String getName() {
        return name;
    }

    public MonitorState getState() {
        return state;
    }

    public long getValidations() {
        return validations.get();
    }

    public long getViolations() {
        return violations.get();
    }

    public MonitorStatus status() {
        return new MonitorStatus(name, state, validations.get(), violations.get());
    }

    public void reset() {
        validations.set(0);
        violations.set(0);
        state = MonitorState.OK;
    }
}
