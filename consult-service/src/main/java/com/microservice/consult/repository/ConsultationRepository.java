package com.microservice.consult.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microservice.consult.ConsultationStatus;
import com.microservice.consult.model.Consultation;

import java.util.List;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {
    List<Consultation> findByPatientId(Long patientId);
    List<Consultation> findByDoctorId(Long doctorId);
    List<Consultation> findByStatus(ConsultationStatus status);
}
