package com.skillconnect.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class AccountDtos {
    private AccountDtos() {}

    public record UpdateProfileRequest(
        @NotBlank @Size(min = 3, max = 100) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @Size(max = 32) String phone,
        @Size(max = 100) String city,
        @Size(max = 200) String address,
        UUID categoryId,
        @Min(0) @Max(80) Integer experience,
        @Size(max = 500) String bio,
        @Size(min = 1, max = 30) List<@NotBlank @Size(max = 80) String> skills,
        @DecimalMin("0.00") @DecimalMax("9999999999.99") BigDecimal rate,
        @Pattern(regexp = "available|busy") String availability,
        Boolean notifyRequests,
        Boolean notifyMessages
    ) {}

    public record AvailabilityRequest(
        @NotBlank @Pattern(regexp = "available|busy") String availability
    ) {}

    public record ServiceLocationRequest(
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude
    ) {}

    public record NearbyWorkersRequest(
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @NotNull @Min(1) @Max(100) Integer radius,
        String q,
        String city,
        UUID categoryId,
        @Pattern(regexp = "available|busy") String availability,
        @Pattern(regexp = "rating|price_asc|price_desc|jobs") String sort,
        @Min(1) Integer page,
        @Min(1) @Max(100) Integer limit
    ) {}

    public record PasswordChangeRequest(
        @NotBlank @Size(min = 1, max = 72) String currentPassword,
        @NotBlank @Size(min = 8, max = 72) String password
    ) {}

    public record DeactivateRequest(
        @NotBlank @Size(min = 1, max = 72) String currentPassword
    ) {}
}
