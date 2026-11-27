package com.microservice.consult.request;

import java.time.LocalDateTime;

import com.microservice.consult.ConsultationStatus;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConsultationUpdateRequest(
        @NotNull @Future LocalDateTime scheduledAt,
        @NotBlank @Size(max = 500) String reason,
        @Size(max = 2000) String notes,
        @NotNull ConsultationStatus status
) { }
