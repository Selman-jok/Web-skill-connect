package com.skillconnect.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class BookingDtos {
    private BookingDtos() {}

    public record UploadPayload(
        @NotBlank String mime,
        @NotBlank String content,
        @Size(max = 120) String title
    ) {}

    public record CreateBookingRequest(
        @NotNull UUID workerId,
        @NotBlank @Size(min = 5, max = 100) String title,
        @NotBlank @Size(min = 20, max = 1000) String description,
        @NotBlank @Size(min = 1, max = 200) String location,
        @NotBlank String preferredAt,
        @DecimalMin("0.00") @DecimalMax("9999999999.99") BigDecimal budget,
        @Size(max = 5) List<@Valid UploadPayload> photos
    ) {}

    public record TransitionRequest(
        @NotBlank @Pattern(regexp = "accept|reject|start|complete|confirm|cancel") String action
    ) {}

    public record ReviewRequest(
        @NotNull @Min(1) @Max(5) Integer rating,
        @Size(max = 500) String comment
    ) {}

    public record PaymentInitiateRequest(
        @NotBlank @Size(min = 2, max = 60) String provider
    ) {}

    public record VerificationSubmitRequest(
        @NotNull @Valid UploadPayload governmentId,
        @NotNull @Valid UploadPayload certificate
    ) {}

    public record VerificationDecisionRequest(
        @NotBlank @Pattern(regexp = "in_review|approved|rejected") String status,
        @Size(max = 500) String reason
    ) {}

    public record MessageSendRequest(
        @NotBlank @Size(min = 1, max = 2000) String body
    ) {}
}
