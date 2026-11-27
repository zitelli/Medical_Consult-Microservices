package com.microservice.consult.response;

import java.time.LocalDateTime;

import com.microservice.consult.ConsultationStatus;
import com.microservice.consult.dto.UserDTO;
import com.microservice.consult.model.Consultation.EmailStatus;

/** Enriched view: includes user details fetched from user-service. */
public record ConsultationDetailResponse(
        Long id,
        UserDTO patient,
        UserDTO doctor,
        LocalDateTime scheduledAt,
        String reason,
        String notes,
        ConsultationStatus status,
        EmailStatus emailStatus,
        java.time.Instant createdAt
) { }
