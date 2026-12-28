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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    /** Exactly the correct box of case 1. */
    private static final String CORRECT_BOX = """
            {"noFracture": false, "boundingBox": {"x": 165, "y": 642, "width": 140, "height": 147}}""";
    private static final String NO_FRACTURE = """
            {"noFracture": true, "boundingBox": null}""";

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

    private ResultActions attempt(UserEntity user, long caseId, String body) throws Exception {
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
        assertEquals(Set.of("caseId", "bodyPart", "imageUrl"), fields);
        mockMvc.perform(get(next.get("imageUrl").asText()).header("Authorization", bearer(student)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
    }

    @Test
    void everyCaseComesOnceAndThenTheOneAnsweredLongestAgo() throws Exception {
        List<Long> answered = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            long caseId = next().get("caseId").asLong();
            assertFalse(answered.contains(caseId), "repeated too early: " + caseId);
            answered.add(caseId);
            attempt(student, caseId, NO_FRACTURE).andExpect(status().isCreated());
        }

        assertEquals(answered.get(0), next().get("caseId").asLong());
        attempt(student, answered.get(0), NO_FRACTURE).andExpect(status().isCreated());
        assertEquals(answered.get(1), next().get("caseId").asLong());
    }

    @Test
    void theCorrectBoxGetsTheFullScoreAndTheAnswer() throws Exception {
        attempt(student, 1, CORRECT_BOX)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptId").isNumber())
                .andExpect(jsonPath("$.caseId").value(1))
                .andExpect(jsonPath("$.iou").value(1.0))
                .andExpect(jsonPath("$.verdict").value("CORRECT"))
                .andExpect(jsonPath("$.fractureExpected").value(true))
                .andExpect(jsonPath("$.studentBox.x").value(165))
                .andExpect(jsonPath("$.expected.length()").value(1))
                .andExpect(jsonPath("$.expected[0].y").value(642));
    }

    @Test
    void sayingNoFractureOnAFractureIsWrong() throws Exception {
        attempt(student, 1, NO_FRACTURE)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.iou").value(0.0))
                .andExpect(jsonPath("$.verdict").value("WRONG"))
                .andExpect(jsonPath("$.studentBox").isEmpty())
                .andExpect(jsonPath("$.expected.length()").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"noFracture\": false}",
            "{\"noFracture\": true, \"boundingBox\": {\"x\": 1, \"y\": 1, \"width\": 5, \"height\": 5}}",
            "{\"boundingBox\": {\"x\": 1, \"y\": 1, \"width\": 0, \"height\": 5}}",
            "{\"boundingBox\": {\"x\": 5000, \"y\": 5000, \"width\": 5, \"height\": 5}}"
    })
    void anInvalidAnswerIsRejectedAndNotSaved(String body) throws Exception {
        attempt(student, 1, body).andExpect(status().isBadRequest());

        read(student, "/attempts").andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void unknownCaseIsNotFound() throws Exception {
        attempt(student, 999, NO_FRACTURE).andExpect(status().isNotFound());
        read(student, "/999/image").andExpect(status().isNotFound());
    }

    @Test
    void historyHasTheStatisticsAndTheNewestAttemptFirst() throws Exception {
        attempt(student, 1, CORRECT_BOX);
        attempt(student, 2, NO_FRACTURE);

        read(student, "/attempts")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.averageIou").value(0.5))
                .andExpect(jsonPath("$.correct").value(1))
                .andExpect(jsonPath("$.attempts[0].createdAt").value(org.hamcrest.Matchers.endsWith("Z")))
                .andExpect(jsonPath("$.attempts[0].caseId").value(2))
                .andExpect(jsonPath("$.attempts[1].verdict").value("CORRECT"));
    }

    @Test
    void aStudentSeesOnlyTheirOwnAttempts() throws Exception {
        attempt(student, 1, CORRECT_BOX);

        read(otherStudent, "/attempts")
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.averageIou").value(0.0))
                .andExpect(jsonPath("$.attempts.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PATIENT", "DOCTOR", "ADMINISTRATOR"})
    void onlyStudentsCanPractice(Role role) throws Exception {
        UserEntity user = userRepository.save(new UserEntity("Other", "other@mail.com", "hash", role));

        read(user, "/next").andExpect(status().isForbidden());
        read(user, "/1/image").andExpect(status().isForbidden());
        read(user, "/attempts").andExpect(status().isForbidden());
        attempt(user, 1, CORRECT_BOX).andExpect(status().isForbidden());
    }

    @Test
    void withoutATokenNothingIsReachable() throws Exception {
        mockMvc.perform(get("/api/practice/next")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/practice/1/image")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/practice/attempts")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/practice/1/attempts").contentType(MediaType.APPLICATION_JSON)
                .content(NO_FRACTURE)).andExpect(status().isUnauthorized());
    }
}
