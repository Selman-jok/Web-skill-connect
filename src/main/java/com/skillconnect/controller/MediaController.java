package com.skillconnect.controller;

import com.skillconnect.common.ApiResponse;
import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.dto.BookingDtos.*;
import com.skillconnect.service.MediaService;
import com.skillconnect.service.MediaService.MediaContent;
import com.skillconnect.service.MediaService.MediaSummary;
import com.skillconnect.service.VerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Media, Portfolio & Verification", description = "Media file retrieval, worker portfolio, and identity/certificate verification")
public class MediaController {
    private final MediaService mediaService;
    private final VerificationService verificationService;

    public MediaController(MediaService mediaService, VerificationService verificationService) {
        this.mediaService = mediaService;
        this.verificationService = verificationService;
    }

    @GetMapping("/media/{id}")
    @Operation(summary = "Retrieve public avatar/portfolio media or scoped private booking/verification files")
    public ResponseEntity<byte[]> getMedia(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser user) {
        MediaContent file = mediaService.loadMedia(id, user);
        String disposition = "application/pdf".equals(file.mime()) ? "attachment" : "inline";
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.mime()))
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
            .cacheControl(CacheControl.noStore().cachePrivate())
            .body(file.content());
    }

    @GetMapping("/portfolio")
    @PreAuthorize("hasRole('WORKER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "List current worker portfolio images")
    public ApiResponse<List<Map<String, Object>>> listPortfolio(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.of(mediaService.listPortfolio(user.id()));
    }

    @PostMapping("/portfolio")
    @PreAuthorize("hasRole('WORKER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Upload a new portfolio image")
    public ResponseEntity<ApiResponse<MediaSummary>> addPortfolio(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody UploadPayload file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(mediaService.addPortfolio(user.id(), file)));
    }

    @DeleteMapping("/portfolio/{id}")
    @PreAuthorize("hasRole('WORKER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Delete a portfolio image")
    public ResponseEntity<Void> deletePortfolio(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        mediaService.deletePortfolio(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/verification/mine")
    @PreAuthorize("hasRole('WORKER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get current worker's verification history")
    public ApiResponse<List<Map<String, Object>>> myVerifications(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.of(verificationService.myVerifications(user.id()));
    }

    @PostMapping("/verification")
    @PreAuthorize("hasRole('WORKER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Submit government ID and professional certificate for verification")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submitVerification(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody VerificationSubmitRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.of(verificationService.submit(user.id(), req.governmentId(), req.certificate())));
    }

    @GetMapping("/verification")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Admin: List worker verification queue")
    public ApiResponse<PageResponse<Map<String, Object>>> listVerifications(
        @RequestParam(required = false) @Pattern(regexp = "pending|in_review|approved|rejected") String status,
        @RequestParam(required = false, defaultValue = "1") @Min(1) int page,
        @RequestParam(required = false, defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.of(verificationService.listForAdmin(status, page, limit));
    }

    @GetMapping("/verification/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Admin: Inspect verification submission and evidence metadata")
    public ApiResponse<Map<String, Object>> verificationDetail(@PathVariable UUID id) {
        return ApiResponse.of(verificationService.detailForAdmin(id));
    }

    @PatchMapping("/verification/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Admin: Mark verification as in_review, approved, or rejected")
    public ApiResponse<Map<String, Object>> decideVerification(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @Valid @RequestBody VerificationDecisionRequest req) {
        return ApiResponse.of(verificationService.decide(id, user.id(), req.status(), req.reason()));
    }
}
