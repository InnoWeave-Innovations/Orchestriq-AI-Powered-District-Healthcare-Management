package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.MedicineRedistributionRun;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MedicineRedistributionRunResponse(
        UUID redistributionRunId,
        UUID demandAnalysisRunId,
        String status,
        Integer recommendationCount,
        String failureReason,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        OffsetDateTime createdAt
) {

    public static MedicineRedistributionRunResponse from(
            MedicineRedistributionRun run
    ) {
        return new MedicineRedistributionRunResponse(
                run.getRedistributionRunId(),
                run.getDemandAnalysisRunId(),
                run.getStatus(),
                run.getRecommendationCount(),
                run.getFailureReason(),
                run.getStartedAt(),
                run.getCompletedAt(),
                run.getCreatedAt()
        );
    }
}