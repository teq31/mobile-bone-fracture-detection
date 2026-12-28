package com.bonefracture.monitor;

import com.bonefracture.audit.AuditEntry;
import com.bonefracture.audit.AuditLog;

import java.time.Instant;

public class AnalysisAccessMonitor extends Monitor {

    private final AuditLog auditLog;

    public AnalysisAccessMonitor(AuditLog auditLog) {
        super("analysis-access");
        this.auditLog = auditLog;
        MonitorRegistry.register(this);
    }

    public void recordAllowed(Long requesterId, Long analysisId) {
        validation(detail(requesterId, analysisId));
    }

    public void recordDenied(Long requesterId, Long analysisId) {
        violation(detail(requesterId, analysisId));
        auditLog.record(new AuditEntry(Instant.now(), actor(requesterId),
                "ANALYSIS_ACCESS_DENIED", "analysis " + analysisId, false));
    }

    private String detail(Long requesterId, Long analysisId) {
        return "requester=" + actor(requesterId) + " analysis=" + analysisId;
    }

    public AuditLog auditLog() {
        return auditLog;
    }

    private String actor(Long requesterId) {
        return requesterId == null ? "unknown" : String.valueOf(requesterId);
    }
}
