
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.Bed;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BedRepository extends JpaRepository<Bed, UUID> {

    // 1. DUPLICATE BED VALIDATION

    boolean existsByWard_WardIdAndBedNumberIgnoreCase(
            UUID wardId,
            String bedNumber
    );

    boolean existsByWard_WardIdAndBedNumberIgnoreCaseAndBedIdNot(
            UUID wardId,
            String bedNumber,
            UUID bedId
    );

    // 2. RETRIEVE BEDS BY WARD

    List<Bed> findAllByWard_WardId(UUID wardId);

    List<Bed> findAllByWard_WardIdAndStatus(
            UUID wardId,
            String status
    );

    List<Bed> findAllByWard_WardIdAndBedNumberContainingIgnoreCase(
            UUID wardId,
            String bedNumber
    );

    // 3. RETRIEVE BEDS BY FACILITY

    List<Bed> findAllByWard_Facility_FacilityId(
            UUID facilityId
    );

    List<Bed> findAllByWard_Facility_FacilityIdAndStatus(
            UUID facilityId,
            String status
    );

    // 4. RETRIEVE BED BY ID AND FACILITY

    Optional<Bed> findByBedIdAndWard_Facility_FacilityId(
            UUID bedId,
            UUID facilityId
    );

    // 5. RETRIEVE ALL BEDS

    List<Bed> findAllBy();

    // 6. FILTER BY STATUS AND TYPE

    List<Bed> findAllByStatus(String status);

    List<Bed> findAllByBedType(String bedType);

    // 7. SEARCH BEDS

    List<Bed> findAllByBedNumberContainingIgnoreCase(
            String bedNumber
    );

    List<Bed> findAllByWard_Facility_FacilityIdAndBedNumberContainingIgnoreCase(
            UUID facilityId,
            String bedNumber
    );

    // 8. DOCTOR FACILITY ASSIGNMENTS

    @Query(value = """
            SELECT dha.facility_id
            FROM public.doctors d
            JOIN public.doctor_hospital_assignments dha
                ON dha.doctor_id = d.doctor_id
            WHERE d.user_id = :userId
              AND d.status = 'ACTIVE'
              AND dha.status = 'ACTIVE'
              AND dha.unassigned_at IS NULL
            """, nativeQuery = true)
    List<UUID> findActiveDoctorFacilityIds(
            @Param("userId") UUID userId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bed b WHERE b.bedId = :bedId")
    Optional<Bed> findByBedIdForUpdate(
            @Param("bedId") UUID bedId
    );
}
