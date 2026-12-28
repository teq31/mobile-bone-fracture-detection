package com.bonefracture.api;

import com.bonefracture.monitor.AnalysisPipelineMonitor.Step;
import com.bonefracture.monitor.AnalysisPipelineMonitor.Trace;
import com.bonefracture.monitor.AnalysisPipelineMonitorAspect;
import com.bonefracture.monitor.MonitorEventLog;
import com.bonefracture.persistence.UserEntity;
import com.bonefracture.persistence.UserRepository;
import com.bonefracture.security.TokenService;
import com.bonefracture.user.Role;
import com.bonefracture.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// what the MOP monitors saw, for administrators only
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MonitorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    private String adminToken;
    private String patientToken;

    @BeforeEach
    void setUp() {
        userService.register(Role.ADMINISTRATOR, "Admin", "admin@mail.com", "admin1234");
        userService.register(Role.PATIENT, "Ion", "ion@mail.com", "pass1234");
        adminToken = bearer("admin@mail.com");
        patientToken = bearer("ion@mail.com");
        AnalysisPipelineMonitorAspect.monitor().reset();
        MonitorEventLog.clear();
    }

    private String bearer(String email) {
        UserEntity user = userRepository.findByEmail(email).orElseThrow();
        return "Bearer " + tokenService.createToken(user);
    }

    @Test
    void adminSeesEveryMonitorWithItsCounts() throws Exception {
        mockMvc.perform(get("/api/admin/monitors").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItems("analysis-pipeline", "analysis-access")))
                .andExpect(jsonPath("$[?(@.name == 'analysis-pipeline')].state").value("OK"))
                .andExpect(jsonPath("$[?(@.name == 'analysis-pipeline')].violations").value(0));
    }

    @Test
    void adminCanResetTheMonitors() throws Exception {
        mockMvc.perform(delete("/api/admin/monitors").header("Authorization", adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void adminSeesTheLastEventsNewestFirst() throws Exception {
        var monitor = AnalysisPipelineMonitorAspect.monitor();
        Trace trace = monitor.start();
        monitor.event(trace, Step.CONVERT);
        monitor.event(trace, Step.DETECT);

        mockMvc.perform(get("/api/admin/monitors/events").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].monitor").value("analysis-pipeline"))
                .andExpect(jsonPath("$[0].kind").value("VIOLATION"))
                .andExpect(jsonPath("$[0].detail", startsWith("run=" + trace.id() + " DETECT not allowed")))
                .andExpect(jsonPath("$[0].time").isString())
                .andExpect(jsonPath("$[1].kind").value("OBSERVED"))
                .andExpect(jsonPath("$[1].detail").value("run=" + trace.id() + " CONVERT"));
    }

    @Test
    void otherRolesAreRefused() throws Exception {
        mockMvc.perform(get("/api/admin/monitors/events").header("Authorization", patientToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/monitors").header("Authorization", patientToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/admin/monitors").header("Authorization", patientToken))
                .andExpect(status().isForbidden());
    }
}
