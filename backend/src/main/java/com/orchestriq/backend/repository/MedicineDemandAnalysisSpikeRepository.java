
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineDemandAnalysisSpike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface MedicineDemandAnalysisSpikeRepository
        extends JpaRepository<MedicineDemandAnalysisSpike, UUID> {

    List<MedicineDemandAnalysisSpike> findByResultId(UUID resultId);

    List<MedicineDemandAnalysisSpike>
    findByResultIdOrderByConsumptionDateAsc(UUID resultId);

    List<MedicineDemandAnalysisSpike> findByResultIdIn(
            Collection<UUID> resultIds
    );
}
