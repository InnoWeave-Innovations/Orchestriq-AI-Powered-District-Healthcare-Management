
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.DoctorHospitalAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorHospitalAssignmentRepository
        extends JpaRepository<DoctorHospitalAssignment, UUID> {

    Optional<DoctorHospitalAssignment> findByDoctorIdAndFacilityId(
            UUID doctorId,
            UUID facilityId
    );

    boolean existsByDoctorIdAndFacilityId(
            UUID doctorId,
            UUID facilityId
    );

    List<DoctorHospitalAssignment> findAllByDoctorId(UUID doctorId);

    List<DoctorHospitalAssignment> findAllByFacilityId(UUID facilityId);

    List<DoctorHospitalAssignment> findAllByFacilityIdAndStatus(
            UUID facilityId,
            String status
    );

    List<DoctorHospitalAssignment> findAllByDoctorIdAndStatus(
            UUID doctorId,
            String status
    );
}
