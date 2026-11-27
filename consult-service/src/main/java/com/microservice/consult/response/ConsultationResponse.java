package com.microservice.consult.response;

import java.time.LocalDateTime;

import com.microservice.consult.ConsultationStatus;
import com.microservice.consult.model.Consultation;
import com.microservice.consult.model.Consultation.EmailStatus;

public record ConsultationResponse(
        Long id, Long patientId, Long doctorId, LocalDateTime scheduledAt,
        String reason, String notes, ConsultationStatus status,
        EmailStatus emailStatus, java.time.Instant createdAt
) {
    public static ConsultationResponse from(Consultation c) {
        return new ConsultationResponse(c.getId(), c.getPatientId(), c.getDoctorId(),
                c.getScheduledAt(), c.getReason(), c.getNotes(), c.getStatus(),
                c.getEmailStatus(), c.getCreatedAt());
    }
}
