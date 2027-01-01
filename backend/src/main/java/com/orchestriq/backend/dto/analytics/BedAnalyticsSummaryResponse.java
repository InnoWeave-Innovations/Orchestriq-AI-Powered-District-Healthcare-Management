package com.orchestriq.backend.dto.analytics;

import java.util.List;
import java.util.UUID;

public record BedAnalyticsSummaryResponse(

        long totalBeds,
        long occupiedBeds,
        long availableBeds,
        long maintenanceBeds,
        long blockedBeds,

        long occupancyStatusMismatches,

        double occupancyPercentage,

        List<FacilityBedSummary> facilitySummaries

) {

    public record FacilityBedSummary(

            UUID facilityId,
            String facilityName,

            long totalBeds,
            long occupiedBeds,
            long availableBeds,
            long maintenanceBeds,
            long blockedBeds,

            long occupancyStatusMismatches,

            double occupancyPercentage,

            List<BedTypeSummary> bedTypeSummaries

    ) {
    }

    public record BedTypeSummary(

            String bedType,
            long totalBeds,
            long occupiedBeds,
            long availableBeds,
            long maintenanceBeds,
            long blockedBeds

    ) {
    }
}