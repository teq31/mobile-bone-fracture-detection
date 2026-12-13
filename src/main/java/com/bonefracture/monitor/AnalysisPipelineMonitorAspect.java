package com.bonefracture.monitor;

import com.bonefracture.monitor.AnalysisPipelineMonitor.Step;
import com.bonefracture.monitor.AnalysisPipelineMonitor.Trace;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;

// Observes the steps of every analysis and feeds them to AnalysisPipelineMonitor.
// Calls (not executions) are watched, so a step answered from the cache still counts.
// A step out of order is blocked: the analysis stops with MonitorViolationException.
@Aspect
public class AnalysisPipelineMonitorAspect {

    private static final AnalysisPipelineMonitor MONITOR = new AnalysisPipelineMonitor();
    private static final ThreadLocal<Trace> RUN = new ThreadLocal<>();

    static {
        MonitorRegistry.register(MONITOR);
    }

    public static AnalysisPipelineMonitor monitor() {
        return MONITOR;
    }

    @Pointcut("execution(* com.bonefracture.analysis.XRayAnalysisService+.analyzeXRay(..))"
            + " || execution(* com.bonefracture.analysis.XRayAnalysisService+.compareModels(com.bonefracture.user.Doctor, ..))")
    void analysis() {
    }

    @Pointcut("cflow(analysis()) && !within(com.bonefracture.monitor..*)")
    void inAnalysis() {
    }

    @Around("analysis()")
    public Object watch(ProceedingJoinPoint joinPoint) throws Throwable {
        if (RUN.get() != null) {
            return joinPoint.proceed();
        }
        Trace trace = begin();
        try {
            Object result = joinPoint.proceed();
            MONITOR.finish(trace);
            return result;
        } catch (Throwable error) {
            MONITOR.abort(trace);
            throw error;
        } finally {
            end();
        }
    }

    @AfterReturning("call(com.bonefracture.xray.XRayImage com.bonefracture.xray.adapter.XRayImageSource+.toXRayImage(..))"
            + " && inAnalysis()")
    public void converted() {
        step(Step.CONVERT);
    }

    @AfterReturning(pointcut = "call(boolean com.bonefracture.xray.XRayImage.validate()) && inAnalysis()",
            returning = "valid", argNames = "valid")
    public void validated(boolean valid) {
        Trace trace = RUN.get();
        if (trace == null) {
            return;
        }
        if (valid) {
            step(Step.VALIDATE);
        } else {
            MONITOR.invalid(trace);
        }
    }

    @Before("call(com.bonefracture.xray.XRayImage com.bonefracture.xray.ImagePreprocessor+.*(..)) && inAnalysis()")
    public void preprocessing() {
        step(Step.PREPROCESS);
    }

    @Before("(call(com.bonefracture.detection.AnalysisResult com.bonefracture.detection.DetectionModel+.detect(..))"
            + " || call(java.util.List com.bonefracture.analysis.FractureAnalysisFacade.compareModels(com.bonefracture.xray.XRayImage)))"
            + " && inAnalysis()")
    public void detecting() {
        step(Step.DETECT);
    }

    @Before("call(* com.bonefracture.history.HistoryRepository.save(..)) && inAnalysis()")
    public void saving() {
        step(Step.SAVE);
    }

    // package-private so the blocking can be tested without weaving
    static Trace begin() {
        Trace trace = MONITOR.start();
        RUN.set(trace);
        return trace;
    }

    static void end() {
        RUN.remove();
    }

    static void step(Step step) {
        Trace trace = RUN.get();
        if (trace != null && !MONITOR.event(trace, step)) {
            throw new MonitorViolationException("Analysis stopped by the pipeline monitor: "
                    + MONITOR.getLastViolation());
        }
    }
}
