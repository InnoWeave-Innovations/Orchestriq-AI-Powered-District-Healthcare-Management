
package com.orchestriq.backend.dto;

import java.util.UUID;

public record MedicineDemandAnalysisSummaryResponse(

        UUID runId,
        MedicineDemandAnalysisRunResponse latestRun,

        long totalFacilitiesAnalysed,
        long totalMedicinesAnalysed,

        long criticalRiskCount,
        long highRiskCount,
        long mediumRiskCount,
        long lowRiskCount,
        long undeterminedRiskCount,

        long insufficientDataCount,
        long zeroStockWarningCount,

        long spikeEventCount,
        long medicinesWithSpikesCount

) {
}
