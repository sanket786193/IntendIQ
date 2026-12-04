package com.incidentiq.user.infrastructure.web.controller;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.user.application.port.in.ListUsersUseCase;
import com.incidentiq.user.application.result.UserSummaryResult;
import com.incidentiq.user.infrastructure.web.dto.response.AdminUserSummaryResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {

    private final ListUsersUseCase listUsersUseCase;

    public AdminUserController(ListUsersUseCase listUsersUseCase) {
        this.listUsersUseCase = listUsersUseCase;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PagedResponse<AdminUserSummaryResponse>> listUsers(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        PagedResponse<UserSummaryResult> result = listUsersUseCase.listUsers(page, size);
        PagedResponse<AdminUserSummaryResponse> response = new PagedResponse<>(
                result.content().stream().map(AdminUserSummaryResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages(),
                result.first(),
                result.last()
        );
        return ResponseEntity.ok(response);
    }
}
