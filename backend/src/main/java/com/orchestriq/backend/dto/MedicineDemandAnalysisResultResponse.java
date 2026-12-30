
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.MedicineDemandAnalysisResult;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record MedicineDemandAnalysisResultResponse(

        UUID resultId,
        UUID runId,
        UUID facilityId,
        UUID medicineId,

        Long totalHistoricalConsumption,
        Integer observationPeriodDays,
        Integer availableDays,

        BigDecimal averageDailyUsage,
        BigDecimal expectedDemand,

        Long usableStock,
        BigDecimal daysOfStock,

        Integer minimumStockLevel,
        Integer reorderLevel,
        Integer maximumStockLevel,

        String stockSettingsStatus,
        String riskLevel,
        String spikeStatus,
        String analysisStatus,

        boolean zeroStockWarning,

        OffsetDateTime analyzedAt

) {

    public static MedicineDemandAnalysisResultResponse from(
            MedicineDemandAnalysisResult result
    ) {

        return new MedicineDemandAnalysisResultResponse(

                result.getResultId(),
                result.getRunId(),
                result.getFacilityId(),
                result.getMedicineId(),

                result.getTotalHistoricalConsumption(),
                result.getObservationPeriodDays(),
                result.getAvailableDays(),

                result.getAverageDailyUsage(),
                result.getExpectedDemand(),

                result.getUsableStock(),
                result.getDaysOfStock(),

                result.getMinimumStockLevel(),
                result.getReorderLevel(),
                result.getMaximumStockLevel(),

                result.getStockSettingsStatus(),
                result.getRiskLevel(),
                result.getSpikeStatus(),
                result.getAnalysisStatus(),

                result.isZeroStockWarning(),

                result.getAnalyzedAt()
        );
    }
}
