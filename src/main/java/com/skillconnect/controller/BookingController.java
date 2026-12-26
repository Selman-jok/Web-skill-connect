package com.skillconnect.controller;

import com.skillconnect.common.ApiResponse;
import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.dto.BookingDtos.*;
import com.skillconnect.service.BookingService;
import com.skillconnect.service.BookingService.BookingView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/requests")
@Validated
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Service Requests & Payments", description = "Booking creation, workflow transitions, reviews, and ETB payment initiation")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    @Operation(summary = "List role-scoped service requests")
    public ApiResponse<PageResponse<BookingView>> list(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestParam(required = false) @Pattern(regexp = "pending|accepted|in_progress|completed|confirmed|cancelled|rejected") String status,
        @RequestParam(required = false) String q,
        @RequestParam(required = false, defaultValue = "1") @Min(1) int page,
        @RequestParam(required = false, defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.of(bookingService.list(user, status, q, page, limit));
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Create a new service booking request")
    public ResponseEntity<ApiResponse<BookingView>> create(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody CreateBookingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(bookingService.create(user, req)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get booking details including timeline, attachments, review, and payment")
    public ApiResponse<Map<String, Object>> detail(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        return ApiResponse.of(bookingService.details(user, id));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('CUSTOMER','WORKER')")
    @Operation(summary = "Transition booking status (accept, reject, start, complete, confirm, cancel)")
    public ApiResponse<BookingView> transition(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @Valid @RequestBody TransitionRequest req) {
        return ApiResponse.of(bookingService.transition(user, id, req.action()));
    }

    @PostMapping("/{id}/review")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Submit a 1-5 star review after job completion")
    public ResponseEntity<ApiResponse<Map<String, Object>>> review(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @Valid @RequestBody ReviewRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.of(bookingService.review(user, id, req.rating(), req.comment())));
    }

    @PostMapping("/{id}/payments/initiate")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Create a pending ETB payment record for a booked request")
    public ApiResponse<Map<String, Object>> initiatePayment(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @Valid @RequestBody PaymentInitiateRequest req) {
        return ApiResponse.of(bookingService.initiatePayment(user, id, req.provider()));
    }
}
