
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineRedistributionRun;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MedicineRedistributionRunRepository
        extends JpaRepository<MedicineRedistributionRun, UUID> {

    Optional<MedicineRedistributionRun>
    findByDemandAnalysisRunId(UUID demandAnalysisRunId);

    boolean existsByDemandAnalysisRunId(UUID demandAnalysisRunId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r
        FROM MedicineRedistributionRun r
        WHERE r.redistributionRunId = :runId
    """)
    Optional<MedicineRedistributionRun> findByIdForUpdate(
            @Param("runId") UUID runId
    );
}
