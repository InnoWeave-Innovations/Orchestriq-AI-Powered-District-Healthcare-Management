
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineDemandAnalysisResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MedicineDemandAnalysisResultRepository
        extends JpaRepository<MedicineDemandAnalysisResult, UUID> {

    List<MedicineDemandAnalysisResult> findByRunId(UUID runId);

    List<MedicineDemandAnalysisResult> findByFacilityId(UUID facilityId);

    List<MedicineDemandAnalysisResult> findByMedicineId(UUID medicineId);

    Optional<MedicineDemandAnalysisResult>
    findByRunIdAndFacilityIdAndMedicineId(
            UUID runId,
            UUID facilityId,
            UUID medicineId
    );

    boolean existsByRunIdAndFacilityIdAndMedicineId(
            UUID runId,
            UUID facilityId,
            UUID medicineId
    );

    boolean existsByRunIdAndFacilityId(UUID runId, UUID facilityId);
}
