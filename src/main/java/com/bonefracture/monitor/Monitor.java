package com.bonefracture.monitor;

import java.util.concurrent.atomic.AtomicLong;

public abstract class Monitor {

    private final String name;
    private final AtomicLong validations = new AtomicLong();
    private final AtomicLong violations = new AtomicLong();
    private volatile MonitorState state = MonitorState.OK;

    protected Monitor(String name) {
        this.name = name;
    }

    protected void validation() {
        validations.incrementAndGet();
    }

    protected void violation() {
        violations.incrementAndGet();
        state = MonitorState.VIOLATED;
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
