package com.bonefracture.api;

import com.bonefracture.persistence.UserEntity;
import com.bonefracture.persistence.UserRepository;
import com.bonefracture.security.TokenService;
import com.bonefracture.user.Role;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Practice for students through the REST API: a case without its answer, the score, the history.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PracticeControllerTest {

    /** Exactly the correct box of wrist-1. */
    private static final String CORRECT_BOX = """
            {"box": {"x": 165, "y": 642, "width": 140, "height": 147}}""";
    private static final String NO_FRACTURE = """
            {"noFracture": true}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private ObjectMapper objectMapper;

    private UserEntity student;
    private UserEntity otherStudent;

    @BeforeEach
    void setUp() {
        student = userRepository.save(new UserEntity("Ana Pop", "ana@student.com", "hash", Role.STUDENT));
        otherStudent = userRepository.save(new UserEntity("Dan Rus", "dan@student.com", "hash", Role.STUDENT));
    }

    private String bearer(UserEntity user) {
        return "Bearer " + tokenService.createToken(user);
    }

    private ResultActions read(UserEntity user, String path) throws Exception {
        return mockMvc.perform(get("/api/practice" + path).header("Authorization", bearer(user)));
    }

    private ResultActions attempt(UserEntity user, String caseId, String body) throws Exception {
        return mockMvc.perform(post("/api/practice/{caseId}/attempts", caseId).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode next() throws Exception {
        return objectMapper.readTree(read(student, "/next").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    void nextCaseHasTheImageButNotTheAnswer() throws Exception {
        JsonNode next = next();

        Set<String> fields = new HashSet<>();
        next.fieldNames().forEachRemaining(fields::add);
        assertEquals(Set.of("caseId", "bodyPart", "imageUrl", "width", "height"), fields);
        mockMvc.perform(get(next.get("imageUrl").asText()).header("Authorization", bearer(student)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
    }

    @Test
    void everyCaseComesOnceBeforeOneRepeats() throws Exception {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            String caseId = next().get("caseId").asText();
            assertTrue(seen.add(caseId), "repeated too early: " + caseId);
            attempt(student, caseId, NO_FRACTURE).andExpect(status().isCreated());
        }
        assertTrue(seen.contains(next().get("caseId").asText()));
    }

    @Test
    void theCorrectBoxGetsTheFullScoreAndTheAnswer() throws Exception {
        attempt(student, "wrist-1", CORRECT_BOX)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptId").isNumber())
                .andExpect(jsonPath("$.caseId").value("wrist-1"))
                .andExpect(jsonPath("$.iou").value(1.0))
                .andExpect(jsonPath("$.verdict").value("CORRECT"))
                .andExpect(jsonPath("$.studentBox.x").value(165))
                .andExpect(jsonPath("$.correctBoxes.length()").value(1))
                .andExpect(jsonPath("$.correctBoxes[0].y").value(642));
    }

    @Test
    void sayingNoFractureOnAFractureIsWrong() throws Exception {
        attempt(student, "wrist-1", NO_FRACTURE)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.iou").value(0.0))
                .andExpect(jsonPath("$.verdict").value("WRONG"))
                .andExpect(jsonPath("$.studentBox").isEmpty())
                .andExpect(jsonPath("$.correctBoxes.length()").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"noFracture\": false}",
            "{\"noFracture\": true, \"box\": {\"x\": 1, \"y\": 1, \"width\": 5, \"height\": 5}}",
            "{\"box\": {\"x\": 1, \"y\": 1, \"width\": 0, \"height\": 5}}",
            "{\"box\": {\"x\": 5000, \"y\": 5000, \"width\": 5, \"height\": 5}}"
    })
    void anInvalidAnswerIsRejectedAndNotSaved(String body) throws Exception {
        attempt(student, "wrist-1", body).andExpect(status().isBadRequest());

        read(student, "/attempts").andExpect(jsonPath("$.totalAttempts").value(0));
    }

    @Test
    void unknownCaseIsNotFound() throws Exception {
        attempt(student, "missing", NO_FRACTURE).andExpect(status().isNotFound());
        read(student, "/missing/image").andExpect(status().isNotFound());
    }

    @Test
    void historyHasTheStatisticsAndTheNewestAttemptFirst() throws Exception {
        attempt(student, "wrist-1", CORRECT_BOX);
        attempt(student, "wrist-2", NO_FRACTURE);

        read(student, "/attempts")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(2))
                .andExpect(jsonPath("$.averageIou").value(0.5))
                .andExpect(jsonPath("$.correct").value(1))
                .andExpect(jsonPath("$.close").value(0))
                .andExpect(jsonPath("$.wrong").value(1))
                .andExpect(jsonPath("$.items[0].caseId").value("wrist-2"))
                .andExpect(jsonPath("$.items[1].verdict").value("CORRECT"));
    }

    @Test
    void aStudentSeesOnlyTheirOwnAttempts() throws Exception {
        attempt(student, "wrist-1", CORRECT_BOX);

        read(otherStudent, "/attempts")
                .andExpect(jsonPath("$.totalAttempts").value(0))
                .andExpect(jsonPath("$.averageIou").value(0.0))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PATIENT", "DOCTOR", "ADMINISTRATOR"})
    void onlyStudentsCanPractice(Role role) throws Exception {
        UserEntity user = userRepository.save(new UserEntity("Other", "other@mail.com", "hash", role));

        read(user, "/next").andExpect(status().isForbidden());
        read(user, "/wrist-1/image").andExpect(status().isForbidden());
        read(user, "/attempts").andExpect(status().isForbidden());
        attempt(user, "wrist-1", CORRECT_BOX).andExpect(status().isForbidden());
    }

    @Test
    void withoutATokenNothingIsReachable() throws Exception {
        mockMvc.perform(get("/api/practice/next")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/practice/wrist-1/image")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/practice/attempts")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/practice/wrist-1/attempts").contentType(MediaType.APPLICATION_JSON)
                .content(NO_FRACTURE)).andExpect(status().isUnauthorized());
    }
}
