package com.microservice.user;

import jakarta.validation.constraints.*;

public record UserRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Email @Size(max = 180) String email,
        @NotNull UserRole role
) { }
