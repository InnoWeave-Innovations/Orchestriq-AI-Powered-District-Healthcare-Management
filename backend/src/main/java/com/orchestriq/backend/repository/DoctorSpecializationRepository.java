
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.DoctorSpecialization;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorSpecializationRepository
        extends JpaRepository<DoctorSpecialization, UUID> {

    Optional<DoctorSpecialization> findByDoctorIdAndSpecializationId(
            UUID doctorId,
            UUID specializationId
    );

    boolean existsByDoctorIdAndSpecializationId(
            UUID doctorId,
            UUID specializationId
    );

    List<DoctorSpecialization> findAllByDoctorId(UUID doctorId);

    List<DoctorSpecialization> findAllBySpecializationId(
            UUID specializationId
    );

    List<DoctorSpecialization> findAllByDoctorIdAndStatus(
            UUID doctorId,
            String status
    );

    List<DoctorSpecialization> findAllBySpecializationIdAndStatus(
            UUID specializationId,
            String status
    );
}
