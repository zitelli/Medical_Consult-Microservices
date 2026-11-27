package com.microservice.consult;

import java.time.LocalDateTime;

public record ConfirmationMessage(
        Long consultationId,
        String patientName,
        String patientEmail,
        String doctorName,
        LocalDateTime scheduledAt,
        String reason
) { }