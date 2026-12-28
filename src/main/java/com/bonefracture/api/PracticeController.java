package com.bonefracture.api;

import com.bonefracture.api.dto.PracticeDtos.AttemptRequest;
import com.bonefracture.api.dto.PracticeDtos.AttemptResponse;
import com.bonefracture.api.dto.PracticeDtos.AttemptsResponse;
import com.bonefracture.api.dto.PracticeDtos.CaseResponse;
import com.bonefracture.persistence.PracticeAttemptEntity;
import com.bonefracture.practice.PracticeService;
import com.bonefracture.security.RequiresRole;
import com.bonefracture.user.Role;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Practice for the logged-in student (the user id comes from the JWT).
 * GET /api/practice/next, GET /api/practice/{caseId}/image,
 * POST /api/practice/{caseId}/attempts, GET /api/practice/attempts
 */
@RestController
@RequestMapping("/api/practice")
public class PracticeController {

    private final PracticeService practiceService;

    public PracticeController(PracticeService practiceService) {
        this.practiceService = practiceService;
    }

    @GetMapping("/next")
    @RequiresRole(Role.STUDENT)
    public CaseResponse next(@AuthenticationPrincipal Jwt jwt) {
        return CaseResponse.from(practiceService.next(userId(jwt)));
    }

    @GetMapping("/{caseId}/image")
    @RequiresRole(Role.STUDENT)
    public ResponseEntity<byte[]> image(@PathVariable String caseId) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(practiceService.readImage(caseId));
    }

    @PostMapping("/{caseId}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresRole(Role.STUDENT)
    public AttemptResponse attempt(@AuthenticationPrincipal Jwt jwt, @PathVariable String caseId,
                                   @RequestBody AttemptRequest request) {
        PracticeAttemptEntity attempt = practiceService.attempt(userId(jwt), caseId, request.toMark());
        return AttemptResponse.from(attempt, practiceService.getCase(caseId));
    }

    @GetMapping("/attempts")
    @RequiresRole(Role.STUDENT)
    public AttemptsResponse attempts(@AuthenticationPrincipal Jwt jwt) {
        return AttemptsResponse.from(practiceService.history(userId(jwt)));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
