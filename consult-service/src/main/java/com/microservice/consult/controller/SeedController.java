package com.microservice.consult.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.microservice.consult.request.ConsultationBulkRequest;
import com.microservice.consult.response.ConsultationResponse;
import com.microservice.consult.service.ConsultationService;

import java.util.List;

@RestController
@RequestMapping("/api/seed")
public class SeedController {

    private final ConsultationService service;

    public SeedController(ConsultationService service) { this.service = service; }

    /** Bulk-create consultations. Each row is validated against user-service. */
    @PostMapping("/consultations")
    @ResponseStatus(HttpStatus.CREATED)
    public List<ConsultationResponse> bulkConsultations(
            @Valid @RequestBody ConsultationBulkRequest req) {
        return req.consultations().stream()
                .map(service::create)
                .toList();
    }
}