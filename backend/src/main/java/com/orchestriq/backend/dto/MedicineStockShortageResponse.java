package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.MedicineStockShortageOccurrence;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MedicineStockShortageResponse(
        UUID occurrenceId,
        UUID facilityId,
        UUID medicineId,
        Integer reorderLevel,
        Integer latestUsableStock,
        String status,
        OffsetDateTime firstDetectedAt,
        OffsetDateTime lastUpdatedAt,
        OffsetDateTime recoveredAt
) {
    public static MedicineStockShortageResponse from(
            MedicineStockShortageOccurrence occurrence) {
        return new MedicineStockShortageResponse(
                occurrence.getOccurrenceId(),
                occurrence.getFacilityId(),
                occurrence.getMedicineId(),
                occurrence.getReorderLevel(),
                occurrence.getLatestUsableStock(),
                occurrence.getStatus(),
                occurrence.getFirstDetectedAt(),
                occurrence.getLastUpdatedAt(),
                occurrence.getRecoveredAt()
        );
    }
}
