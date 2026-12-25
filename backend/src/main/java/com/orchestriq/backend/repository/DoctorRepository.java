
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.Doctor;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorRepository extends JpaRepository<Doctor, UUID> {

    Optional<Doctor> findByUserId(UUID userId);

    Optional<Doctor> findByDoctorCodeIgnoreCase(String doctorCode);

    boolean existsByUserId(UUID userId);

    boolean existsByDoctorCodeIgnoreCase(String doctorCode);

    boolean existsByMedicalRegistrationNumberIgnoreCaseAndRegistrationAuthorityIgnoreCase(
            String medicalRegistrationNumber,
            String registrationAuthority
    );

    List<Doctor> findAllByStatus(String status);
}
