package com.incidentiq.user.infrastructure.web.controller;

import com.incidentiq.user.application.port.in.GetCurrentUserUseCase;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.infrastructure.web.dto.response.UserProfileResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserProfileController {

    private final GetCurrentUserUseCase getCurrentUserUseCase;

    public UserProfileController(GetCurrentUserUseCase getCurrentUserUseCase) {
        this.getCurrentUserUseCase = getCurrentUserUseCase;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        UserId userId = UserId.from(jwt.getSubject());
        return ResponseEntity.ok(UserProfileResponse.from(getCurrentUserUseCase.getCurrentUser(userId)));
    }
}
