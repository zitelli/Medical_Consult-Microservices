package com.microservice.email;

import java.time.LocalDateTime;

public record ConfirmationMessage(
        Long consultationId,
        String patientName,
        String patientEmail,
        String doctorName,
        LocalDateTime scheduledAt,
        String reason
) { }