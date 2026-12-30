
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineRedistributionRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    @Query("""
    SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END
    FROM MedicineRedistributionRecommendation r
    WHERE r.redistributionRunId = :runId
      AND (
          r.sourceFacilityId = :facilityId
          OR r.destinationFacilityId = :facilityId
      )
""")
    boolean existsByRunIdAndFacilityInvolved(
            @Param("runId") UUID runId,
            @Param("facilityId") UUID facilityId
    );
}
