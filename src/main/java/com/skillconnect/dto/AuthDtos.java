package com.skillconnect.dto;

import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
        @NotBlank @Pattern(regexp = "customer|worker", message = "Role must be customer or worker.") String role,
        @NotBlank @Size(min = 3, max = 100) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 1, max = 32) String phone,
        @NotBlank @Size(min = 1, max = 100) String city,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank String confirmPassword,
        UUID categoryId,
        @Min(0) @Max(80) Integer experience,
        List<@NotBlank @Size(max = 80) String> skills,
        @Size(max = 500) String bio
    ) {}

    public record LoginRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 1, max = 72) String password
    ) {}

    public record ForgotPasswordRequest(
        @NotBlank @Email @Size(max = 254) String email
    ) {}

    public record ResetPasswordRequest(
        @NotBlank @Pattern(regexp = "^[a-f0-9]{64}$", message = "Invalid reset token.") String token,
        @NotBlank @Size(min = 8, max = 72) String password
    ) {}
}
