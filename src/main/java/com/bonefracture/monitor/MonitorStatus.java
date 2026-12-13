package com.bonefracture.monitor;

public record MonitorStatus(String name, MonitorState state, long validations, long violations) {
}
