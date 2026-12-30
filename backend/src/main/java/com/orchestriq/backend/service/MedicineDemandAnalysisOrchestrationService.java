
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import com.orchestriq.backend.repository.MedicineDemandAnalysisRunRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class MedicineDemandAnalysisOrchestrationService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    private final MedicineDemandAnalysisRunRepository runRepository;
    private final MedicineDemandAnalysisService analysisService;

    private final TransactionTemplate executionTransactionTemplate;
    private final TransactionTemplate stateTransactionTemplate;

    public MedicineDemandAnalysisOrchestrationService(
            MedicineDemandAnalysisRunRepository runRepository,
            MedicineDemandAnalysisService analysisService,
            PlatformTransactionManager transactionManager
    ) {
        this.runRepository = runRepository;
        this.analysisService = analysisService;

        this.executionTransactionTemplate =
                new TransactionTemplate(transactionManager);

        this.executionTransactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );

        this.stateTransactionTemplate =
                new TransactionTemplate(transactionManager);

        this.stateTransactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
    }

    public MedicineDemandAnalysisRun createRun(
            String runType,
            LocalDate analysisDate,
            UUID requestedBy
    ) {
        return createRun(runType, analysisDate, requestedBy, null);
    }

    public MedicineDemandAnalysisRun createRun(
            String runType,
            LocalDate analysisDate,
            UUID requestedBy,
            UUID facilityId
    ) {

        return stateTransactionTemplate.execute(status -> {

            if (MedicineDemandAnalysisRun.RUN_TYPE_SCHEDULED
                    .equals(runType)) {

                boolean alreadyRunning =
                        runRepository.existsByAnalysisDateAndRunTypeAndStatus(
                                analysisDate,
                                runType,
                                MedicineDemandAnalysisRun.STATUS_RUNNING
                        );

                boolean alreadySuccessful =
                        runRepository.existsByAnalysisDateAndRunTypeAndStatus(
                                analysisDate,
                                runType,
                                MedicineDemandAnalysisRun.STATUS_SUCCESS
                        );

                if (alreadyRunning || alreadySuccessful) {
                    throw new IllegalStateException(
                            "A scheduled analysis run already exists "
                                    + "for this analysis date."
                    );
                }
            }

            MedicineDemandAnalysisRun run =
                    MedicineDemandAnalysisRun.create(
                            runType,
                            analysisDate,
                            requestedBy,
                            facilityId
                    );

            return runRepository.saveAndFlush(run);
        });
    }

    /**
     * Executes a new analysis run.
     */
    public void executeRun(UUID runId) {
        executeRunInternal(runId, false);
    }

    /**
     * Executes an analysis attempt.
     *
     * Results and SUCCESS status are committed atomically.
     * A failed execution rolls back and schedules a retry separately.
     */
    private void executeRunInternal(
            UUID runId,
            boolean retryExecution
    ) {

        if (runId == null) {
            throw new IllegalArgumentException(
                    "Analysis run ID is required."
            );
        }

        try {

            executionTransactionTemplate.execute(status -> {

                MedicineDemandAnalysisRun run =
                        runRepository.findByRunIdForUpdate(runId)
                                .orElseThrow(() ->
                                        new IllegalArgumentException(
                                                "Analysis run not found: "
                                                        + runId
                                        )
                                );

                if (!MedicineDemandAnalysisRun.STATUS_RUNNING
                        .equals(run.getStatus())) {
                    return false;
                }

                if (retryExecution) {

                    if (run.getNextRetryAt() == null
                            || run.getNextRetryAt().isAfter(
                            OffsetDateTime.now(BUSINESS_ZONE)
                    )) {
                        return false;
                    }
                }

                run.clearScheduledRetry();

                // Facility scope is read from the persisted run.
                // It remains unchanged across all retry attempts.
                analysisService.generateResults(run);

                run.markSuccess();

                runRepository.save(run);

                return true;
            });

        } catch (RuntimeException executionException) {

            scheduleNextAttempt(runId, executionException);
        }
    }

    /**
     * Schedules the next retry or marks the run FAILED.
     */
    private void scheduleNextAttempt(
            UUID runId,
            RuntimeException executionException
    ) {

        stateTransactionTemplate.executeWithoutResult(status -> {

            MedicineDemandAnalysisRun run =
                    runRepository.findByRunIdForUpdate(runId)
                            .orElseThrow(() ->
                                    new IllegalStateException(
                                            "Analysis run not found: "
                                                    + runId
                                    )
                            );

            if (!MedicineDemandAnalysisRun.STATUS_RUNNING
                    .equals(run.getStatus())) {
                return;
            }

            String failureReason = executionException.getMessage();

            if (failureReason == null || failureReason.isBlank()) {
                failureReason =
                        executionException.getClass().getSimpleName();
            }

            if (run.getRetryCount() != null
                    && run.getRetryCount()
                    >= MedicineDemandAnalysisRun.MAX_RETRY_COUNT) {

                run.markFailed(failureReason);

            } else {

                run.scheduleRetry(failureReason);
            }

            runRepository.save(run);
        });
    }

    /**
     * Executes a retry when its scheduled time has arrived.
     */
    public void executeDueRetry(UUID runId) {

        if (runId == null) {
            return;
        }

        executeRunInternal(runId, true);
    }

    /**
     * District Admin: creates and executes a district-wide manual run.
     */
    public UUID executeManualRun(UUID requestedBy) {

        MedicineDemandAnalysisRun run = createRun(
                MedicineDemandAnalysisRun.RUN_TYPE_MANUAL_DISTRICT,
                LocalDate.now(BUSINESS_ZONE),
                requestedBy
        );

        executeRun(run.getRunId());

        return run.getRunId();
    }

    /**
     * Hospital Admin: creates and executes a facility-scoped manual run.
     */
    public UUID executeManualHospitalRun(
            UUID requestedBy,
            UUID facilityId
    ) {

        if (requestedBy == null) {
            throw new IllegalArgumentException(
                    "Requesting user is required."
            );
        }

        if (facilityId == null) {
            throw new IllegalArgumentException(
                    "Hospital facility is required."
            );
        }

        MedicineDemandAnalysisRun run = createRun(
                MedicineDemandAnalysisRun.RUN_TYPE_MANUAL_HOSPITAL,
                LocalDate.now(BUSINESS_ZONE),
                requestedBy,
                facilityId
        );

        executeRun(run.getRunId());

        return run.getRunId();
    }
}
