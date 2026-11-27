package com.microservice.consult.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.microservice.consult.ConsultationStatus;
import com.microservice.consult.model.Consultation.EmailStatus;
import com.microservice.consult.request.ConsultationRequest;
import com.microservice.consult.request.ConsultationUpdateRequest;
import com.microservice.consult.response.ConsultationDetailResponse;
import com.microservice.consult.response.ConsultationResponse;
import com.microservice.consult.service.ConsultationService;

import java.util.List;

@RestController
@RequestMapping("/api/consultations")
public class ConsultationController {

    private final ConsultationService service;

    public ConsultationController(ConsultationService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConsultationResponse create(@Valid @RequestBody ConsultationRequest req) {
        return service.create(req);
    }

    @GetMapping
    public List<ConsultationResponse> list() {
        return service.findAll();
    }

    @GetMapping("/patient/{patientId}")
    public List<ConsultationResponse> byPatient(@PathVariable Long patientId) {
        return service.findByPatient(patientId);
    }

    @GetMapping("/doctor/{doctorId}")
    public List<ConsultationResponse> byDoctor(@PathVariable Long doctorId) {
        return service.findByDoctor(doctorId);
    }

    @GetMapping("/{id}")
    public ConsultationResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    /** Enriched with patient/doctor names — this is what the React table consumes. */
    @GetMapping("/{id}/detail")
    public ConsultationDetailResponse getDetail(@PathVariable Long id) {
        return service.findDetail(id);
    }

    @PutMapping("/{id}")
    public ConsultationResponse update(@PathVariable Long id,
                                       @Valid @RequestBody ConsultationUpdateRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
    
    @PatchMapping("/{id}/status/{status}")
    public ConsultationResponse changeStatus(@PathVariable Long id,
                                              @PathVariable ConsultationStatus status) {
        return service.changeStatus(id, status);
    }
    
    @PatchMapping("/{id}/email-status/{status}")
    public void updateEmailStatus(@PathVariable Long id,
                                  @PathVariable EmailStatus status) {
        service.updateEmailStatus(id, status);
    }
    
    @PostMapping("/{id}/retry-email")
    public ConsultationResponse retryEmail(@PathVariable Long id) {
        return service.retryEmail(id);
    }
    
}
