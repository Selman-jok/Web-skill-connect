package com.skillconnect.controller;

import com.skillconnect.common.ApiResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.dto.AccountDtos.*;
import com.skillconnect.dto.BookingDtos.UploadPayload;
import com.skillconnect.service.AccountService;
import com.skillconnect.service.MediaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/account")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Account & Profile", description = "Personal account, worker profile, availability, service location, and password security")
public class AccountController {
    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    @Operation(summary = "Read current user and worker profile details")
    public ApiResponse<Map<String, Object>> profile(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.of(accountService.profile(user));
    }

    @PutMapping
    @Operation(summary = "Update personal and worker profile fields")
    public ApiResponse<AuthenticatedUser.UserView> update(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody UpdateProfileRequest req) {
        return ApiResponse.of(accountService.updateProfile(user, req));
    }

    @PutMapping("/avatar")
    @Operation(summary = "Upload and replace profile avatar image")
    public ApiResponse<MediaService.MediaSummary> avatar(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody UploadPayload file) {
        return ApiResponse.of(accountService.setAvatar(user, file));
    }

    @GetMapping("/service-location")
    @PreAuthorize("hasRole('WORKER')")
    @Operation(summary = "Check if worker service location coordinates are saved")
    public ApiResponse<Map<String, Boolean>> getServiceLocation(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.of(Map.of("saved", accountService.hasServiceLocation(user.id())));
    }

    @PutMapping("/service-location")
    @PreAuthorize("hasRole('WORKER')")
    @Operation(summary = "Save worker service area coordinates (rounded to 2 decimal places)")
    public ResponseEntity<Void> putServiceLocation(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody ServiceLocationRequest req) {
        accountService.updateServiceLocation(user.id(), req.latitude(), req.longitude());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/service-location")
    @PreAuthorize("hasRole('WORKER')")
    @Operation(summary = "Clear saved worker service area coordinates")
    public ResponseEntity<Void> deleteServiceLocation(@AuthenticationPrincipal AuthenticatedUser user) {
        accountService.clearServiceLocation(user.id());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/availability")
    @PreAuthorize("hasRole('WORKER')")
    @Operation(summary = "Toggle worker availability between available and busy")
    public ResponseEntity<Void> availability(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody AvailabilityRequest req) {
        accountService.updateAvailability(user.id(), req.availability());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/password")
    @Operation(summary = "Change password and revoke existing sessions")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody PasswordChangeRequest req) {
        accountService.secureAccount(user, req.currentPassword(), req.password());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    @Operation(summary = "Deactivate customer or worker account and revoke sessions")
    public ResponseEntity<Void> deactivate(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody DeactivateRequest req) {
        accountService.secureAccount(user, req.currentPassword(), null);
        return ResponseEntity.noContent().build();
    }
}
