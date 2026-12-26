package com.bonefracture.monitor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class MonitorRegistry {

    private static final Map<String, Monitor> MONITORS = new ConcurrentHashMap<>();

    private MonitorRegistry() {
    }

    public static void register(Monitor monitor) {
        MONITORS.put(monitor.getName(), monitor);
    }

    public static List<MonitorStatus> statuses() {
        return MONITORS.values().stream()
                .map(Monitor::status)
                .toList();
    }

    public static void reset() {
        MONITORS.values().forEach(Monitor::reset);
        MonitorEventLog.clear();
    }
}
