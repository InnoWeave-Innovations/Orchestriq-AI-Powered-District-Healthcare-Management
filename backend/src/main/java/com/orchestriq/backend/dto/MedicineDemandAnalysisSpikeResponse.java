
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.MedicineDemandAnalysisSpike;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record MedicineDemandAnalysisSpikeResponse(
        UUID spikeId,
        UUID resultId,
        UUID facilityId,
        UUID medicineId,
        LocalDate consumptionDate,
        Long actualDailyConsumption,
        BigDecimal averageDailyUsage,
        BigDecimal spikeThreshold,
        BigDecimal excessConsumption,
        Integer consumptionTransactionCount,
        OffsetDateTime detectedAt
) {
    public static MedicineDemandAnalysisSpikeResponse from(
            MedicineDemandAnalysisSpike spike,
            UUID facilityId,
            UUID medicineId
    ) {
        return new MedicineDemandAnalysisSpikeResponse(
                spike.getSpikeId(),
                spike.getResultId(),
                facilityId,
                medicineId,
                spike.getConsumptionDate(),
                spike.getActualDailyConsumption(),
                spike.getAverageDailyUsage(),
                spike.getSpikeThreshold(),
                spike.getExcessConsumption(),
                spike.getConsumptionTransactionCount(),
                spike.getDetectedAt()
        );
    }
}
