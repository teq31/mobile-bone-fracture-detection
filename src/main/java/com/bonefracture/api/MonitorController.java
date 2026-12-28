package com.bonefracture.api;

import com.bonefracture.monitor.AnalysisAccessMonitorAspect;
import com.bonefracture.monitor.AnalysisPipelineMonitorAspect;
import com.bonefracture.monitor.MonitorEvent;
import com.bonefracture.monitor.MonitorEventLog;
import com.bonefracture.monitor.MonitorRegistry;
import com.bonefracture.monitor.MonitorStatus;
import com.bonefracture.security.RequiresRole;
import com.bonefracture.user.Role;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;

// what the MOP monitors saw: state, validations and violations of each one
@RestController
@RequestMapping("/api/admin/monitors")
public class MonitorController {

    public MonitorController() {
        // a monitor registers itself when its aspect class loads; load them now so the list
        // shows every monitor from the start, not only those that saw an event
        AnalysisPipelineMonitorAspect.monitor();
        AnalysisAccessMonitorAspect.monitor();
    }

    @GetMapping
    @RequiresRole(Role.ADMINISTRATOR)
    public List<MonitorStatus> monitors() {
        return MonitorRegistry.statuses().stream()
                .sorted(Comparator.comparing(MonitorStatus::name))
                .toList();
    }

    // the last events of every monitor, newest first: the same lines as "[MOP]" in the server log
    @GetMapping("/events")
    @RequiresRole(Role.ADMINISTRATOR)
    public List<MonitorEvent> events() {
        return MonitorEventLog.recent();
    }

    @DeleteMapping
    @RequiresRole(Role.ADMINISTRATOR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset() {
        MonitorRegistry.reset();
    }
}
