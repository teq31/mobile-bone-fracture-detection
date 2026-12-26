package com.bonefracture.monitor;

import java.time.Instant;

// one thing a monitor saw; logged as "[MOP] <monitor> <KIND> <detail>"
public record MonitorEvent(Instant time, String monitor, Kind kind, String detail) {

    public enum Kind { OBSERVED, VALIDATION, VIOLATION, ABORTED }

    public String logLine() {
        String line = "[MOP] " + monitor + " " + kind;
        return detail == null || detail.isEmpty() ? line : line + " " + detail;
    }
}
