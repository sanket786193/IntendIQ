package com.incidentiq.auth.infrastructure.web.controller;

import com.incidentiq.auth.application.command.ChangePasswordCommand;
import com.incidentiq.auth.application.command.LoginCommand;
import com.incidentiq.auth.application.command.LogoutCommand;
import com.incidentiq.auth.application.command.RefreshTokenCommand;
import com.incidentiq.auth.application.command.RegisterUserCommand;
import com.incidentiq.auth.application.port.in.ChangePasswordUseCase;
import com.incidentiq.auth.application.port.in.LoginUseCase;
import com.incidentiq.auth.application.port.in.LogoutUseCase;
import com.incidentiq.auth.application.port.in.RefreshTokenUseCase;
import com.incidentiq.auth.application.port.in.RegisterUserUseCase;
import com.incidentiq.auth.application.result.AuthTokensResult;
import com.incidentiq.auth.application.result.RegisteredUserResult;
import com.incidentiq.auth.infrastructure.web.dto.request.ChangePasswordRequest;
import com.incidentiq.auth.infrastructure.web.dto.request.LoginRequest;
import com.incidentiq.auth.infrastructure.web.dto.request.LogoutRequest;
import com.incidentiq.auth.infrastructure.web.dto.request.RefreshTokenRequest;
import com.incidentiq.auth.infrastructure.web.dto.request.RegisterRequest;
import com.incidentiq.auth.infrastructure.web.dto.response.AuthTokensResponse;
import com.incidentiq.auth.infrastructure.web.dto.response.RegisterResponse;
import com.incidentiq.user.domain.model.UserId;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final RegisterUserUseCase registerUserUseCase;
    private final LoginUseCase loginUseCase;
    private final RefreshTokenUseCase refreshTokenUseCase;
    private final LogoutUseCase logoutUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;

    public AuthController(
            RegisterUserUseCase registerUserUseCase,
            LoginUseCase loginUseCase,
            RefreshTokenUseCase refreshTokenUseCase,
            LogoutUseCase logoutUseCase,
            ChangePasswordUseCase changePasswordUseCase
    ) {
        this.registerUserUseCase = registerUserUseCase;
        this.loginUseCase = loginUseCase;
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.logoutUseCase = logoutUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest
    ) {
        RegisteredUserResult result = registerUserUseCase.register(new RegisterUserCommand(
                request.firstName(),
                request.lastName(),
                request.email(),
                request.password(),
                httpRequest.getRemoteAddr()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(RegisterResponse.from(result));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthTokensResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthTokensResult result = loginUseCase.login(new LoginCommand(
                request.email(),
                request.password(),
                httpRequest.getRemoteAddr()
        ));
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(AuthTokensResponse.from(result));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthTokensResponse> refresh(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthTokensResult result = refreshTokenUseCase.refresh(new RefreshTokenCommand(
                request.refreshToken(),
                httpRequest.getRemoteAddr()
        ));
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(AuthTokensResponse.from(result));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody(required = false) LogoutRequest request
    ) {
        UserId authenticatedUserId = jwt != null ? UserId.from(jwt.getSubject()) : null;
        String refreshToken = request != null ? request.refreshToken() : null;
        logoutUseCase.logout(new LogoutCommand(authenticatedUserId, refreshToken));
        return ResponseEntity.noContent()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        changePasswordUseCase.changePassword(new ChangePasswordCommand(
                UserId.from(jwt.getSubject()),
                request.currentPassword(),
                request.newPassword()
        ));
        return ResponseEntity.noContent()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .build();
    }
}
