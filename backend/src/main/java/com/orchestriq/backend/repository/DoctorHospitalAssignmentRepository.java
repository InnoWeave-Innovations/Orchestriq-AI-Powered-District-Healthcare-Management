
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.DoctorHospitalAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Query(value = """
            SELECT DISTINCT dha.facility_id
            FROM public.doctors d
            JOIN public.doctor_hospital_assignments dha
                ON dha.doctor_id = d.doctor_id
            WHERE d.user_id = :userId
              AND d.status = 'ACTIVE'
              AND dha.status = 'ACTIVE'
              AND dha.unassigned_at IS NULL
            ORDER BY dha.facility_id
            """, nativeQuery = true)
    List<UUID> findActiveFacilityIdsByUserId(
            @Param("userId") UUID userId
    );
}
