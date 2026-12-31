package com.orchestriq.backend.dto.analytics;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record MedicineStockRiskSummaryResponse(

        UUID analysisRunId,
        LocalDate analysisDate,

        long totalMedicinesAnalysed,

        long criticalRiskCount,
        long highRiskCount,
        long mediumRiskCount,
        long lowRiskCount,
        long undeterminedRiskCount,

        long insufficientDataCount,
        long zeroStockWarningCount,

        List<FacilityRiskDistribution> riskByFacility,
        List<MedicineRiskDistribution> riskByMedicine

) {

    public record FacilityRiskDistribution(
            UUID facilityId,
            String facilityName,
            long criticalRiskCount,
            long highRiskCount,
            long mediumRiskCount,
            long lowRiskCount,
            long undeterminedRiskCount
    ) {
    }

    public record MedicineRiskDistribution(
            UUID medicineId,
            String medicineName,
            long criticalRiskCount,
            long highRiskCount,
            long mediumRiskCount,
            long lowRiskCount,
            long undeterminedRiskCount
    ) {
    }
}