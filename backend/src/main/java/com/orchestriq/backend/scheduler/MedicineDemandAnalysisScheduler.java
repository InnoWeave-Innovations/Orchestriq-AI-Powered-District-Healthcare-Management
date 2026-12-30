
package com.orchestriq.backend.scheduler;

import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import com.orchestriq.backend.repository.MedicineDemandAnalysisRunRepository;
import com.orchestriq.backend.service.MedicineDemandAnalysisOrchestrationService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Component
public class MedicineDemandAnalysisScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(MedicineDemandAnalysisScheduler.class);

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    private final MedicineDemandAnalysisRunRepository runRepository;
    private final MedicineDemandAnalysisOrchestrationService orchestrationService;

    public MedicineDemandAnalysisScheduler(
            MedicineDemandAnalysisRunRepository runRepository,
            MedicineDemandAnalysisOrchestrationService orchestrationService
    ) {
        this.runRepository = runRepository;
        this.orchestrationService = orchestrationService;
    }

    /**
     * Starts the daily district-wide medicine demand analysis
     * at midnight Asia/Kolkata.
     */
    @Scheduled(
            cron = "0 0 0 * * *",
            zone = "Asia/Kolkata"
    )
    public void executeDailyAnalysis() {

        LocalDate analysisDate =
                LocalDate.now(BUSINESS_ZONE);

        logger.info(
                "Starting scheduled medicine demand analysis for {}",
                analysisDate
        );

        try {

            MedicineDemandAnalysisRun run =
                    orchestrationService.createRun(
                            MedicineDemandAnalysisRun.RUN_TYPE_SCHEDULED,
                            analysisDate,
                            null
                    );

            orchestrationService.executeRun(run.getRunId());

        } catch (Exception exception) {

            logger.error(
                    "Unable to start scheduled medicine demand analysis for {}",
                    analysisDate,
                    exception
            );
        }
    }

    /**
     * Checks for due retries every minute.
     */
    @Scheduled(
            cron = "0 * * * * *",
            zone = "Asia/Kolkata"
    )
    public void executeDueRetries() {

        OffsetDateTime currentTime =
                OffsetDateTime.now(BUSINESS_ZONE);

        List<MedicineDemandAnalysisRun> dueRuns =
                runRepository.findDueRetries(
                        MedicineDemandAnalysisRun.STATUS_RUNNING,
                        currentTime
                );

        if (dueRuns.isEmpty()) {
            return;
        }

        logger.info(
                "Found {} medicine demand analysis retries due for execution",
                dueRuns.size()
        );

        for (MedicineDemandAnalysisRun run : dueRuns) {

            UUID runId = run.getRunId();

            logger.info(
                    "Starting medicine demand analysis retry. runId={}, retryCount={}, nextRetryAt={}",
                    runId,
                    run.getRetryCount(),
                    run.getNextRetryAt()
            );

            try {

                orchestrationService.executeDueRetry(runId);

                logger.info(
                        "Medicine demand analysis retry execution returned. runId={}",
                        runId
                );

            } catch (Exception exception) {

                logger.error(
                        "Unable to execute medicine demand analysis retry {}",
                        runId,
                        exception
                );
            }
        }
    }
}
