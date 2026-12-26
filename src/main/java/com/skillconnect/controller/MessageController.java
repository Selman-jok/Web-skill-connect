package com.skillconnect.controller;

import com.skillconnect.common.ApiResponse;
import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.dto.BookingDtos.MessageSendRequest;
import com.skillconnect.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/messages")
@Validated
@PreAuthorize("hasAnyRole('CUSTOMER','WORKER')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Messaging", description = "Request-scoped conversations and unread tracking")
public class MessageController {
    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping("/conversations")
    @Operation(summary = "List active booking conversations with unread counts")
    public ApiResponse<PageResponse<Map<String, Object>>> conversations(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestParam(required = false, defaultValue = "1") @Min(1) int page,
        @RequestParam(required = false, defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.of(messageService.conversations(user, page, limit));
    }

    @GetMapping("/requests/{id}")
    @Operation(summary = "Get messages for a booked request")
    public ApiResponse<List<Map<String, Object>>> messages(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID id,
        @RequestParam(required = false) @Min(1) Long before
    ) {
        return ApiResponse.of(messageService.messages(user, id, before));
    }

    @PutMapping("/requests/{id}/read")
    @Operation(summary = "Mark messages in a conversation as read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        messageService.markRead(user, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/requests/{id}")
    @Operation(summary = "Send a chat message on an accepted or active booking")
    public ResponseEntity<ApiResponse<Map<String, Object>>> send(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @Valid @RequestBody MessageSendRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(messageService.send(user, id, req.body())));
    }
}
