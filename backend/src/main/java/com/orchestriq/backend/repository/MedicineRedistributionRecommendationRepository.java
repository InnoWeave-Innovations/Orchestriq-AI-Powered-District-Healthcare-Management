
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineRedistributionRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface MedicineRedistributionRecommendationRepository
        extends JpaRepository<MedicineRedistributionRecommendation, UUID> {

    List<MedicineRedistributionRecommendation>
    findByRedistributionRunId(UUID redistributionRunId);

    List<MedicineRedistributionRecommendation>
    findByRedistributionRunIdOrderByCreatedAtAsc(
            UUID redistributionRunId
    );

    List<MedicineRedistributionRecommendation>
    findBySourceFacilityId(UUID sourceFacilityId);

    List<MedicineRedistributionRecommendation>
    findByDestinationFacilityId(UUID destinationFacilityId);

    List<MedicineRedistributionRecommendation>
    findByMedicineId(UUID medicineId);

    long countByRedistributionRunId(UUID redistributionRunId);
}
