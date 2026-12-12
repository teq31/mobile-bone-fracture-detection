package com.bonefracture.security;

import com.bonefracture.api.ApiExceptionHandler;
import com.bonefracture.persistence.UserEntity;
import com.bonefracture.persistence.UserRepository;
import com.bonefracture.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private UserEntity patient;
    private UserEntity otherPatient;
    private UserEntity admin;

    @BeforeEach
    void setUp() {
        patient = userRepository.save(new UserEntity("John Doe", "john@mail.com", "hash", Role.PATIENT));
        otherPatient = userRepository.save(new UserEntity("Anna Lee", "anna@mail.com", "hash", Role.PATIENT));
        admin = userRepository.save(new UserEntity("Root", "root@clinic.com", "hash", Role.ADMINISTRATOR));
    }

    private String bearer(UserEntity user) {
        return "Bearer " + tokenService.createToken(user);
    }

    private MockMultipartFile png(String name) throws Exception {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_BYTE_GRAY);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return new MockMultipartFile("image", name, "image/png", out.toByteArray());
    }

    private long createAnalysisFor(UserEntity user) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/analyses")
                        .file(png("xray.png"))
                        .param("bodyPart", "WRIST")
                        .header("Authorization", bearer(user)))
                .andExpect(status().isCreated())
                .andReturn();
        return com.jayway.jsonpath.JsonPath.parse(result.getResponse().getContentAsString())
                .read("$.analysisId", Long.class);
    }

    @Test
    void noToken_isUnauthorized() throws Exception {
        mockMvc.perform(get("/api/analyses/history"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tamperedToken_isUnauthorized() throws Exception {
        String tampered = bearer(patient) + "xxx";
        mockMvc.perform(get("/api/analyses/history").header("Authorization", tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void garbageToken_isUnauthorized() throws Exception {
        mockMvc.perform(get("/api/analyses/history").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void patientOnAdminEndpoint_isForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/audit").header("Authorization", bearer(patient)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminOnAdminEndpoint_isAllowed() throws Exception {
        mockMvc.perform(get("/api/admin/audit").header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
    }

    @Test
    void patientCannotReadAnotherPatientsAnalysis() throws Exception {
        long id = createAnalysisFor(patient);
        mockMvc.perform(get("/api/analyses/" + id).header("Authorization", bearer(otherPatient)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/analyses/" + id + "/image").header("Authorization", bearer(otherPatient)))
                .andExpect(status().isNotFound());
    }

    @Test
    void ownerCanReadTheirOwnAnalysis() throws Exception {
        long id = createAnalysisFor(patient);
        mockMvc.perform(get("/api/analyses/" + id).header("Authorization", bearer(patient)))
                .andExpect(status().isOk());
    }

    @Test
    void tooManyWrongPasswords_locksTheAccount() throws Exception {
        String email = "lockme-" + UUID.randomUUID() + "@mail.com";
        userRepository.save(new UserEntity("Lock Me", email, passwordEncoder.encode("correct-password"), Role.PATIENT));

        for (int i = 0; i < LoginAttemptLimiter.MAX_ATTEMPTS; i++) {
            login(email, "wrong-password").andExpect(status().isUnauthorized());
        }
        login(email, "correct-password").andExpect(status().isTooManyRequests());
    }

    @Test
    void nonImageFile_isBadRequest() throws Exception {
        MockMultipartFile text = new MockMultipartFile("image", "notes.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/api/analyses")
                        .file(text)
                        .param("bodyPart", "WRIST")
                        .header("Authorization", bearer(patient)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void expiredToken_isUnauthorized() throws Exception {
        mockMvc.perform(get("/api/analyses/history")
                        .header("Authorization", "Bearer " + expiredTokenFor(patient)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void oversizedUpload_isMappedToPayloadTooLarge() {
        ApiExceptionHandler handler = new ApiExceptionHandler();
        ProblemDetail problem = handler.payloadTooLarge(
                new MaxUploadSizeExceededException(25L * 1024 * 1024));
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE.value(), problem.getStatus());
    }

    private String expiredTokenFor(UserEntity user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("mobile-bone-fracture-detection")
                .issuedAt(now.minus(2, ChronoUnit.HOURS))
                .expiresAt(now.minus(1, ChronoUnit.HOURS))
                .subject(String.valueOf(user.getId()))
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private org.springframework.test.web.servlet.ResultActions login(String email, String password) throws Exception {
        String body = """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
