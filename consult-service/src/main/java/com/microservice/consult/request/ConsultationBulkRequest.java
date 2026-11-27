package com.microservice.consult.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record ConsultationBulkRequest(@NotEmpty @Valid List<ConsultationRequest> consultations) { }
