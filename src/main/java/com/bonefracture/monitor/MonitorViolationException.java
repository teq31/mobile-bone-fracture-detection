package com.bonefracture.monitor;

// thrown by a monitor that blocks the action it caught out of order
public class MonitorViolationException extends IllegalStateException {

    public MonitorViolationException(String message) {
        super(message);
    }
}
