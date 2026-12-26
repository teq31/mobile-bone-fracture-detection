package com.bonefracture.monitor;

import com.bonefracture.monitor.MonitorEvent.Kind;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

// Writes every monitor event to the application log and keeps the last CAPACITY of them,
// so they can be followed on the server (docker compose logs backend | grep MOP)
// and in the app (GET /api/admin/monitors/events).
public final class MonitorEventLog {

    public static final int CAPACITY = 100;
    public static final String LOGGER_NAME = "com.bonefracture.monitor.MOP";

    private static final Logger LOG = Logger.getLogger(LOGGER_NAME);
    private static final Deque<MonitorEvent> EVENTS = new ArrayDeque<>();

    private MonitorEventLog() {
    }

    public static void record(MonitorEvent event) {
        synchronized (EVENTS) {
            if (EVENTS.size() == CAPACITY) {
                EVENTS.removeLast();
            }
            EVENTS.addFirst(event);
        }
        LOG.log(event.kind() == Kind.VIOLATION ? Level.WARNING : Level.INFO, event.logLine());
    }

    // newest first
    public static List<MonitorEvent> recent() {
        synchronized (EVENTS) {
            return List.copyOf(EVENTS);
        }
    }

    public static void clear() {
        synchronized (EVENTS) {
            EVENTS.clear();
        }
    }
}
