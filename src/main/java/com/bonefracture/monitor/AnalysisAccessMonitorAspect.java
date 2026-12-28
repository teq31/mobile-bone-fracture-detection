package com.bonefracture.monitor;

import com.bonefracture.audit.AuditLog;
import com.bonefracture.persistence.AnalysisEntity;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import com.bonefracture.audit.AuditLoggingAspect;
import org.aspectj.lang.Aspects;


import java.util.NoSuchElementException;

@Aspect
public class AnalysisAccessMonitorAspect {

       private static final AnalysisAccessMonitor MONITOR =
            new AnalysisAccessMonitor(Aspects.aspectOf(AuditLoggingAspect.class).getAuditLog());


    @Pointcut("execution(* com.bonefracture.analysis.AnalysisStorageService.get(..)) && args(userId, analysisId)")
    public void analysisAccess(Long userId, Long analysisId) {
    }

    @AfterReturning(pointcut = "analysisAccess(userId, analysisId)", returning = "entity",
            argNames = "userId,analysisId,entity")
    public void accessAllowed(Long userId, Long analysisId, AnalysisEntity entity) {
        MONITOR.recordAllowed(userId, analysisId);
    }

    @AfterThrowing(pointcut = "analysisAccess(userId, analysisId)", throwing = "error",
            argNames = "userId,analysisId,error")
    public void accessDenied(Long userId, Long analysisId, NoSuchElementException error) {
        MONITOR.recordDenied(userId, analysisId);
    }

    public static AnalysisAccessMonitor monitor() {
        return MONITOR;
    }
}
