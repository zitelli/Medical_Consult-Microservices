package com.microservice.consult.service;

import com.microservice.consult.ConfirmationMessage;
import com.microservice.consult.ConsultationStatus;
import com.microservice.consult.UserClient;
import com.microservice.consult.controller.ConsultationEventController;
import com.microservice.consult.dto.UserDTO;
import com.microservice.consult.event.ConsultationEventPublisher;
import com.microservice.consult.exception.ResourceNotFoundException;
import com.microservice.consult.model.Consultation;
import com.microservice.consult.model.Consultation.EmailStatus;
import com.microservice.consult.repository.ConsultationRepository;
import com.microservice.consult.request.ConsultationRequest;
import com.microservice.consult.request.ConsultationUpdateRequest;
import com.microservice.consult.response.ConsultationDetailResponse;
import com.microservice.consult.response.ConsultationResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.List;

@Service
@Transactional
public class ConsultationService {

    private final ConsultationRepository repo;
    private final UserClient userClient;
    private final ConsultationEventPublisher publisher;
    private final ConsultationEventController event;

    public ConsultationService(ConsultationRepository repo, UserClient userClient,
                               ConsultationEventPublisher publisher,
                               ConsultationEventController eventController) {
        this.repo = repo;
        this.userClient = userClient;
        this.publisher = publisher;
        this.event = eventController;
    }

    public ConsultationResponse create(ConsultationRequest req) {
        UserDTO patient = userClient.requireRole(req.patientId(), "PATIENT");
        UserDTO doctor  = userClient.requireRole(req.doctorId(), "DOCTOR");

        Consultation c = new Consultation();
        c.setPatientId(req.patientId());
        c.setDoctorId(req.doctorId());
        c.setScheduledAt(req.scheduledAt());
        c.setReason(req.reason());
        c.setNotes(req.notes());
        c.setStatus(ConsultationStatus.SCHEDULED);
        Consultation saved = repo.save(c);

        afterCommit(() -> {
            event.broadcast("changed");
            publisher.publishConfirmed(new ConfirmationMessage(
                    saved.getId(),
                    patient.name(),
                    patient.email(),
                    doctor.name(),
                    saved.getScheduledAt(),
                    saved.getReason()));
        });

        return ConsultationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ConsultationResponse> findAll() {
        return repo.findAll().stream().map(ConsultationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ConsultationResponse> findByPatient(Long patientId) {
        return repo.findByPatientId(patientId).stream()
                .map(ConsultationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ConsultationResponse> findByDoctor(Long doctorId) {
        return repo.findByDoctorId(doctorId).stream()
                .map(ConsultationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ConsultationResponse findById(Long id) {
        return repo.findById(id).map(ConsultationResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found: " + id));
    }

    @Transactional(readOnly = true)
    public ConsultationDetailResponse findDetail(Long id) {
        Consultation c = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found: " + id));
        UserDTO patient = userClient.getUser(c.getPatientId());
        UserDTO doctor  = userClient.getUser(c.getDoctorId());
        return new ConsultationDetailResponse(
                c.getId(), patient, doctor, c.getScheduledAt(),
                c.getReason(), c.getNotes(), c.getStatus(), c.getEmailStatus(), c.getCreatedAt());
    }

    public ConsultationResponse update(Long id, ConsultationUpdateRequest req) {
        Consultation c = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found: " + id));
        c.setScheduledAt(req.scheduledAt());
        c.setReason(req.reason());
        c.setNotes(req.notes());
        c.setStatus(req.status());
        Consultation saved = repo.save(c);
        afterCommit(() -> event.broadcast("changed"));
        return ConsultationResponse.from(saved);
    }

    public void delete(Long id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Consultation not found: " + id);
        }
        repo.deleteById(id);
        afterCommit(() -> event.broadcast("changed"));
    }

    public ConsultationResponse changeStatus(Long id, ConsultationStatus newStatus) {
        Consultation c = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found: " + id));
        c.setStatus(newStatus);
        Consultation saved = repo.save(c);
        afterCommit(() -> event.broadcast("changed"));
        return ConsultationResponse.from(saved);
    }

    public void updateEmailStatus(Long id, EmailStatus status) {
        Consultation c = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found: " + id));
        c.setEmailStatus(status);
        repo.save(c);
        afterCommit(() -> event.broadcast("changed"));
    }

    public ConsultationResponse retryEmail(Long id) {
        Consultation c = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found: " + id));

        if (c.getEmailStatus() != EmailStatus.FAILED) {
            throw new IllegalStateException(
                    "Only FAILED consultations can be retried. Current: " + c.getEmailStatus());
        }

        UserDTO patient = userClient.getUser(c.getPatientId());
        UserDTO doctor  = userClient.getUser(c.getDoctorId());

        c.setEmailStatus(EmailStatus.PENDING);
        Consultation saved = repo.save(c);

        afterCommit(() -> {
            event.broadcast("changed");
            publisher.publishConfirmed(new ConfirmationMessage(
                    saved.getId(),
                    patient.name(),
                    patient.email(),
                    doctor.name(),
                    saved.getScheduledAt(),
                    saved.getReason()));
        });

        return ConsultationResponse.from(saved);
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override public void afterCommit() { action.run(); }
                    });
        } else {
            action.run();
        }
    }
}