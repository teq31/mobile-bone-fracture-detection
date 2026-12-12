package com.bonefracture.monitor;

import com.bonefracture.persistence.UserEntity;
import com.bonefracture.persistence.UserRepository;
import com.bonefracture.security.TokenService;
import com.bonefracture.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AnalysisAccessMonitorTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    private UserEntity owner;
    private UserEntity intruder;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(new UserEntity("Owner", "owner@mail.com", "hash", Role.PATIENT));
        intruder = userRepository.save(new UserEntity("Intruder", "intruder@mail.com", "hash", Role.PATIENT));
        AnalysisAccessMonitorAspect.monitor().reset();
    }

    private String bearer(UserEntity user) {
        return "Bearer " + tokenService.createToken(user);
    }

    private long createAnalysisFor(UserEntity user) throws Exception {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_BYTE_GRAY);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        var png = new org.springframework.mock.web.MockMultipartFile("image", "xray.png", "image/png", out.toByteArray());
        MvcResult result = mockMvc.perform(multipart("/api/analyses")
                        .file(png)
                        .param("bodyPart", "WRIST")
                        .header("Authorization", bearer(user)))
                .andExpect(status().isCreated())
                .andReturn();
        return com.jayway.jsonpath.JsonPath.parse(result.getResponse().getContentAsString())
                .read("$.analysisId", Long.class);
    }

    @Test
    void ownerAccess_countsAsValidation() throws Exception {
        long before = AnalysisAccessMonitorAspect.monitor().getValidations();
        long id = createAnalysisFor(owner);

        mockMvc.perform(get("/api/analyses/" + id).header("Authorization", bearer(owner)))
                .andExpect(status().isOk());

        assertTrue(AnalysisAccessMonitorAspect.monitor().getValidations() > before);
    }

    @Test
    void foreignAccess_countsAsViolation() throws Exception {
        long id = createAnalysisFor(owner);
        long before = AnalysisAccessMonitorAspect.monitor().getViolations();

        mockMvc.perform(get("/api/analyses/" + id).header("Authorization", bearer(intruder)))
                .andExpect(status().isNotFound());

        assertTrue(AnalysisAccessMonitorAspect.monitor().getViolations() > before);
        assertEquals(MonitorState.VIOLATED, AnalysisAccessMonitorAspect.monitor().getState());
    }
}
