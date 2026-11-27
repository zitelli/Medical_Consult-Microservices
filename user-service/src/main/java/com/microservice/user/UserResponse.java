package com.microservice.user;

public record UserResponse(
        Long id, String name, String email, UserRole role, java.time.Instant createdAt
) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.getCreatedAt());
    }
}