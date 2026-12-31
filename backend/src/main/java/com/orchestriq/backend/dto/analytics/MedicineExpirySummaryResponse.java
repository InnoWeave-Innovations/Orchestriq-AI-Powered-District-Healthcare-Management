package com.orchestriq.backend.dto.analytics;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record MedicineExpirySummaryResponse(

        long totalUsableStock,

        long nearExpiryStock,

        long expiredStock,

        int nearExpiryThresholdDays,

        BatchPage nearExpiryBatches,

        BatchPage expiredBatches

) {

    public record BatchPage(
            List<ExpiryBatch> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    public record ExpiryBatch(
            UUID inventoryId,
            UUID facilityId,
            String facilityName,
            UUID medicineId,
            String medicineName,
            String batchNumber,
            LocalDate expiryDate,
            Integer availableQuantity,
            long daysUntilExpiry
    ) {
    }
}