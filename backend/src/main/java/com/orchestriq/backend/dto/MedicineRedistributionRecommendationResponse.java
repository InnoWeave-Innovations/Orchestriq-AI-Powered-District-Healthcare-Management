package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.MedicineRedistributionRecommendation;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MedicineRedistributionRecommendationResponse(
        UUID recommendationId,
        UUID redistributionRunId,
        UUID medicineId,
        UUID sourceFacilityId,
        UUID destinationFacilityId,
        Long donorSurplus,
        Long recipientShortage,
        Long recommendedQuantity,
        Long donorUsableStock,
        Long recipientUsableStock,
        Integer donorMaximumStockLevel,
        Integer recipientReorderLevel,
        OffsetDateTime createdAt
) {

    public static MedicineRedistributionRecommendationResponse from(
            MedicineRedistributionRecommendation recommendation
    ) {
        return new MedicineRedistributionRecommendationResponse(
                recommendation.getRecommendationId(),
                recommendation.getRedistributionRunId(),
                recommendation.getMedicineId(),
                recommendation.getSourceFacilityId(),
                recommendation.getDestinationFacilityId(),
                recommendation.getDonorSurplus(),
                recommendation.getRecipientShortage(),
                recommendation.getRecommendedQuantity(),
                recommendation.getDonorUsableStock(),
                recommendation.getRecipientUsableStock(),
                recommendation.getDonorMaximumStockLevel(),
                recommendation.getRecipientReorderLevel(),
                recommendation.getCreatedAt()
        );
    }
}