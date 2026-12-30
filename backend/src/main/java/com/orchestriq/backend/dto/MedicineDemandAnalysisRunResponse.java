
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record MedicineDemandAnalysisRunResponse(

        UUID runId,
        String runType,

        LocalDate analysisDate,
        LocalDate observationStartDate,
        LocalDate observationEndDate,

        Integer forecastHorizonDays,

        String status,

        Integer retryCount,
        UUID requestedBy,

        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        OffsetDateTime nextRetryAt,

        String failureReason,
        OffsetDateTime createdAt

) {

    public static MedicineDemandAnalysisRunResponse from(
            MedicineDemandAnalysisRun run
    ) {

        return new MedicineDemandAnalysisRunResponse(

                run.getRunId(),
                run.getRunType(),

                run.getAnalysisDate(),
                run.getObservationStartDate(),
                run.getObservationEndDate(),

                run.getForecastHorizonDays(),

                run.getStatus(),

                run.getRetryCount(),
                run.getRequestedBy(),

                run.getStartedAt(),
                run.getCompletedAt(),
                run.getNextRetryAt(),

                run.getFailureReason(),
                run.getCreatedAt()
        );
    }
}
