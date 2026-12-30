
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MedicineDemandAnalysisRunRepository
        extends JpaRepository<MedicineDemandAnalysisRun, UUID> {

    List<MedicineDemandAnalysisRun> findByAnalysisDateOrderByCreatedAtDesc(
            LocalDate analysisDate
    );

    Optional<MedicineDemandAnalysisRun>
    findFirstByAnalysisDateAndRunTypeAndStatusOrderByCreatedAtDesc(
            LocalDate analysisDate,
            String runType,
            String status
    );

    List<MedicineDemandAnalysisRun> findByStatusOrderByCreatedAtAsc(
            String status
    );

    boolean existsByAnalysisDateAndRunTypeAndStatus(
            LocalDate analysisDate,
            String runType,
            String status
    );

    @Query("""
            SELECT r
            FROM MedicineDemandAnalysisRun r
            WHERE r.status = :status
              AND r.nextRetryAt IS NOT NULL
              AND r.nextRetryAt <= :currentTime
            ORDER BY r.nextRetryAt ASC
            """)
    List<MedicineDemandAnalysisRun> findDueRetries(
            @Param("status") String status,
            @Param("currentTime") OffsetDateTime currentTime
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM MedicineDemandAnalysisRun r
            WHERE r.runId = :runId
            """)
    Optional<MedicineDemandAnalysisRun> findByRunIdForUpdate(
            @Param("runId") UUID runId
    );

    List<MedicineDemandAnalysisRun> findByFacilityIdOrderByCreatedAtDesc(
            UUID facilityId
    );

    List<MedicineDemandAnalysisRun>
    findByFacilityIdIsNullOrFacilityIdOrderByCreatedAtDesc(
            UUID facilityId
    );
}
