
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "medicine_redistribution_recommendations")
public class MedicineRedistributionRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "recommendation_id", nullable = false, updatable = false)
    private UUID recommendationId;

    @Column(name = "redistribution_run_id", nullable = false, updatable = false)
    private UUID redistributionRunId;

    @Column(name = "donor_result_id", nullable = false, updatable = false)
    private UUID donorResultId;

    @Column(name = "recipient_result_id", nullable = false, updatable = false)
    private UUID recipientResultId;

    @Column(name = "medicine_id", nullable = false, updatable = false)
    private UUID medicineId;

    @Column(name = "source_facility_id", nullable = false, updatable = false)
    private UUID sourceFacilityId;

    @Column(name = "destination_facility_id", nullable = false, updatable = false)
    private UUID destinationFacilityId;

    @Column(name = "donor_surplus", nullable = false, updatable = false)
    private Long donorSurplus;

    @Column(name = "recipient_shortage", nullable = false, updatable = false)
    private Long recipientShortage;

    @Column(name = "recommended_quantity", nullable = false, updatable = false)
    private Long recommendedQuantity;

    @Column(name = "donor_usable_stock", nullable = false, updatable = false)
    private Long donorUsableStock;

    @Column(name = "recipient_usable_stock", nullable = false, updatable = false)
    private Long recipientUsableStock;

    @Column(name = "donor_maximum_stock_level", nullable = false, updatable = false)
    private Integer donorMaximumStockLevel;

    @Column(name = "recipient_reorder_level", nullable = false, updatable = false)
    private Integer recipientReorderLevel;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public MedicineRedistributionRecommendation() {
        // Required by JPA.
    }

    public static MedicineRedistributionRecommendation create(
            UUID redistributionRunId,
            MedicineDemandAnalysisResult donor,
            MedicineDemandAnalysisResult recipient,
            long donorSurplus,
            long recipientShortage,
            long recommendedQuantity
    ) {

        if (redistributionRunId == null
                || donor == null
                || recipient == null) {
            throw new IllegalArgumentException(
                    "Redistribution run and analysis results are required."
            );
        }

        if (!donor.getRunId().equals(recipient.getRunId())) {
            throw new IllegalArgumentException(
                    "Donor and recipient must belong to the same analysis run."
            );
        }

        if (!donor.getMedicineId().equals(recipient.getMedicineId())) {
            throw new IllegalArgumentException(
                    "Donor and recipient must have the same medicine."
            );
        }

        if (donor.getFacilityId().equals(recipient.getFacilityId())) {
            throw new IllegalArgumentException(
                    "Source and destination facilities must be different."
            );
        }

        if (donor.getMaximumStockLevel() == null
                || recipient.getReorderLevel() == null) {
            throw new IllegalArgumentException(
                    "Required stock settings are missing."
            );
        }

        if (donor.getUsableStock() == null
                || recipient.getUsableStock() == null) {
            throw new IllegalArgumentException(
                    "Usable stock values are required."
            );
        }

        if (donorSurplus <= 0
                || recipientShortage <= 0
                || recommendedQuantity <= 0
                || recommendedQuantity > donorSurplus
                || recommendedQuantity > recipientShortage) {
            throw new IllegalArgumentException(
                    "Invalid redistribution quantities."
            );
        }

        MedicineRedistributionRecommendation recommendation =
                new MedicineRedistributionRecommendation();

        recommendation.redistributionRunId = redistributionRunId;
        recommendation.donorResultId = donor.getResultId();
        recommendation.recipientResultId = recipient.getResultId();

        recommendation.medicineId = donor.getMedicineId();

        recommendation.sourceFacilityId = donor.getFacilityId();
        recommendation.destinationFacilityId = recipient.getFacilityId();

        recommendation.donorSurplus = donorSurplus;
        recommendation.recipientShortage = recipientShortage;
        recommendation.recommendedQuantity = recommendedQuantity;

        recommendation.donorUsableStock = donor.getUsableStock();
        recommendation.recipientUsableStock = recipient.getUsableStock();

        recommendation.donorMaximumStockLevel =
                donor.getMaximumStockLevel();

        recommendation.recipientReorderLevel =
                recipient.getReorderLevel();

        return recommendation;
    }

    public UUID getRecommendationId() {
        return recommendationId;
    }

    public UUID getRedistributionRunId() {
        return redistributionRunId;
    }

    public UUID getDonorResultId() {
        return donorResultId;
    }

    public UUID getRecipientResultId() {
        return recipientResultId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public UUID getSourceFacilityId() {
        return sourceFacilityId;
    }

    public UUID getDestinationFacilityId() {
        return destinationFacilityId;
    }

    public Long getDonorSurplus() {
        return donorSurplus;
    }

    public Long getRecipientShortage() {
        return recipientShortage;
    }

    public Long getRecommendedQuantity() {
        return recommendedQuantity;
    }

    public Long getDonorUsableStock() {
        return donorUsableStock;
    }

    public Long getRecipientUsableStock() {
        return recipientUsableStock;
    }

    public Integer getDonorMaximumStockLevel() {
        return donorMaximumStockLevel;
    }

    public Integer getRecipientReorderLevel() {
        return recipientReorderLevel;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
