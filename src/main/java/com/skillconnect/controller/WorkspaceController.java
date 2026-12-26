package com.skillconnect.controller;

import com.skillconnect.common.ApiResponse;
import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.service.WorkspaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/workspace")
@Validated
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Workspace, Analytics & Admin", description = "Role dashboards, worker earnings analytics, notifications, and admin account directory")
public class WorkspaceController {
    private final WorkspaceService workspaceService;

    public WorkspaceController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Get role-scoped dashboard statistics")
    public ApiResponse<Map<String, Object>> dashboard(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.of(workspaceService.dashboard(user));
    }

    @GetMapping("/analytics")
    @PreAuthorize("hasRole('WORKER')")
    @Operation(summary = "Worker: 12-month booking and ETB earnings breakdown")
    public ApiResponse<Map<String, Object>> analytics(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.of(workspaceService.analytics(user));
    }

    @GetMapping("/notifications")
    @Operation(summary = "List personal notifications and unread count")
    public ApiResponse<Map<String, Object>> notifications(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestParam(required = false, defaultValue = "1") @Min(1) int page,
        @RequestParam(required = false, defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.of(workspaceService.notifications(user.id(), page, limit));
    }

    @PatchMapping("/notifications/read")
    @Operation(summary = "Mark all personal notifications as read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal AuthenticatedUser user) {
        workspaceService.markNotificationsRead(user.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/accounts")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin: List customer or worker accounts")
    public ApiResponse<PageResponse<Map<String, Object>>> adminAccounts(
        @RequestParam @Pattern(regexp = "customer|worker") String role,
        @RequestParam(required = false) String q,
        @RequestParam(required = false, defaultValue = "1") @Min(1) int page,
        @RequestParam(required = false, defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.of(workspaceService.adminAccounts(role, q, page, limit));
    }

    @GetMapping("/admin/accounts/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin: Inspect customer or worker account detail")
    public ApiResponse<Map<String, Object>> adminAccountDetail(@PathVariable UUID id) {
        return ApiResponse.of(workspaceService.adminAccountDetail(id));
    }
}
