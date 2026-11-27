package com.microservice.consult.request;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public record ConsultationRequest(
        @NotNull Long patientId,
        @NotNull Long doctorId,
        @NotNull @Future LocalDateTime scheduledAt,
        @NotBlank @Size(max = 500) String reason,
        @Size(max = 2000) String notes
) { }
