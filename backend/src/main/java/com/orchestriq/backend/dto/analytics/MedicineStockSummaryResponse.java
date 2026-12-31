package com.orchestriq.backend.dto.analytics;

import java.util.List;
import java.util.UUID;

public record MedicineStockSummaryResponse(

        long totalUsableStock,

        long nearExpiryStock,

        long expiredStock,

        long facilityCount,

        long medicineCount,

        List<FacilityStockSummary> stockByFacility,

        List<MedicineStockDistribution> stockByMedicine

) {

    public record FacilityStockSummary(
            UUID facilityId,
            String facilityName,
            long totalUsableStock
    ) {
    }

    public record MedicineStockDistribution(
            UUID medicineId,
            String medicineName,
            long totalUsableStock
    ) {
    }
}