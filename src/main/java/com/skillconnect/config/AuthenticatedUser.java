package com.skillconnect.config;

import java.util.UUID;

public record AuthenticatedUser(
    UUID id,
    String fullName,
    String email,
    String phone,
    String city,
    String address,
    String role,
    UUID avatar,
    boolean active,
    String tokenHash
) {
    public UserView toView() {
        return new UserView(id, fullName, email, phone, city, address, role, avatar, active);
    }

    public record UserView(
        UUID id,
        String fullName,
        String email,
        String phone,
        String city,
        String address,
        String role,
        UUID avatar,
        boolean active
    ) {
    }
}
