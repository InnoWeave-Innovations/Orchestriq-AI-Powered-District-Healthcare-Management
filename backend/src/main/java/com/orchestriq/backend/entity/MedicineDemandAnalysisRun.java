
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Entity
@Table(name = "medicine_demand_analysis_runs")
public class MedicineDemandAnalysisRun {

    public static final String RUN_TYPE_SCHEDULED = "SCHEDULED";
    public static final String RUN_TYPE_MANUAL_DISTRICT = "MANUAL_DISTRICT";
    public static final String RUN_TYPE_MANUAL_HOSPITAL = "MANUAL_HOSPITAL";

    // Backward compatibility for existing callers.
    public static final String RUN_TYPE_MANUAL = RUN_TYPE_MANUAL_DISTRICT;

    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";

    public static final int DEFAULT_FORECAST_HORIZON_DAYS = 30;
    public static final int OBSERVATION_PERIOD_DAYS = 90;
    public static final int MAX_RETRY_COUNT = 3;

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "run_id", nullable = false, updatable = false)
    private UUID runId;

    @Column(name = "run_type", nullable = false, updatable = false)
    private String runType;

    @Column(name = "facility_id", updatable = false)
    private UUID facilityId;

    @Column(name = "analysis_date", nullable = false, updatable = false)
    private LocalDate analysisDate;

    @Column(name = "observation_start_date", nullable = false, updatable = false)
    private LocalDate observationStartDate;

    @Column(name = "observation_end_date", nullable = false, updatable = false)
    private LocalDate observationEndDate;

    @Column(name = "forecast_horizon_days", nullable = false)
    private Integer forecastHorizonDays = DEFAULT_FORECAST_HORIZON_DAYS;

    @Column(name = "status", nullable = false)
    private String status = STATUS_RUNNING;

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @Column(name = "requested_by")
    private UUID requestedBy;

    @Column(
            name = "started_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "next_retry_at")
    private OffsetDateTime nextRetryAt;

    @Column(name = "failure_reason", columnDefinition = "text")
    private String failureReason;

    @Column(
            name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private OffsetDateTime createdAt;

    protected MedicineDemandAnalysisRun() {
        // Required by JPA.
    }

    public static MedicineDemandAnalysisRun create(
            String runType,
            LocalDate analysisDate,
            UUID requestedBy
    ) {
        return create(runType, analysisDate, requestedBy, null);
    }

    public static MedicineDemandAnalysisRun create(
            String runType,
            LocalDate analysisDate,
            UUID requestedBy,
            UUID facilityId
    ) {

        validateRunScope(runType, facilityId);

        if (analysisDate == null) {
            throw new IllegalArgumentException(
                    "Analysis date is required."
            );
        }

        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        if (analysisDate.isAfter(today)) {
            throw new IllegalArgumentException(
                    "Analysis date cannot be in the future."
            );
        }

        MedicineDemandAnalysisRun run =
                new MedicineDemandAnalysisRun();

        run.runType = runType;
        run.facilityId = facilityId;
        run.analysisDate = analysisDate;

        run.observationStartDate =
                analysisDate.minusDays(OBSERVATION_PERIOD_DAYS - 1);

        run.observationEndDate = analysisDate;

        run.forecastHorizonDays = DEFAULT_FORECAST_HORIZON_DAYS;
        run.status = STATUS_RUNNING;
        run.retryCount = 0;
        run.requestedBy = requestedBy;

        return run;
    }

    private static void validateRunScope(
            String runType,
            UUID facilityId
    ) {

        if (RUN_TYPE_SCHEDULED.equals(runType)
                || RUN_TYPE_MANUAL_DISTRICT.equals(runType)) {

            if (facilityId != null) {
                throw new IllegalArgumentException(
                        "District-wide analysis cannot have a facility ID."
                );
            }

            return;
        }

        if (RUN_TYPE_MANUAL_HOSPITAL.equals(runType)) {

            if (facilityId == null) {
                throw new IllegalArgumentException(
                        "Hospital analysis requires a facility ID."
                );
            }

            return;
        }

        throw new IllegalArgumentException(
                "Invalid analysis run type."
        );
    }

    // Retry scheduling

    public void scheduleRetry(String failureReason) {

        validateRunningStatus();

        if (failureReason == null || failureReason.isBlank()) {
            throw new IllegalArgumentException(
                    "Failure reason is required when scheduling a retry."
            );
        }

        if (retryCount == null || retryCount >= MAX_RETRY_COUNT) {
            throw new IllegalStateException(
                    "Maximum retry count has been reached."
            );
        }

        int[] retryDelaysMinutes = {1, 5, 15};

        this.nextRetryAt = OffsetDateTime.now(BUSINESS_ZONE)
                .plusMinutes(retryDelaysMinutes[retryCount]);

        this.retryCount++;
        this.failureReason = failureReason;
    }

    public void clearScheduledRetry() {
        validateRunningStatus();
        this.nextRetryAt = null;
    }

    // Execution lifecycle

    public void markSuccess() {

        validateRunningStatus();

        this.status = STATUS_SUCCESS;
        this.completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        this.nextRetryAt = null;
        this.failureReason = null;
    }

    public void markFailed(String reason) {

        validateRunningStatus();

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "A failure reason is required."
            );
        }

        this.status = STATUS_FAILED;
        this.completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        this.nextRetryAt = null;
        this.failureReason = reason;
    }

    private void validateRunningStatus() {

        if (!STATUS_RUNNING.equals(status)) {
            throw new IllegalStateException(
                    "Only RUNNING analysis runs can change execution state."
            );
        }
    }

    // Getters

    public UUID getRunId() {
        return runId;
    }

    public String getRunType() {
        return runType;
    }

    public UUID getFacilityId() {
        return facilityId;
    }

    public LocalDate getAnalysisDate() {
        return analysisDate;
    }

    public LocalDate getObservationStartDate() {
        return observationStartDate;
    }

    public LocalDate getObservationEndDate() {
        return observationEndDate;
    }

    public Integer getForecastHorizonDays() {
        return forecastHorizonDays;
    }

    public String getStatus() {
        return status;
    }

    public Integer getRetryCount() {
        return retryCount;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public OffsetDateTime getStartedAt() {
        return startedAt;
    }

    public OffsetDateTime getCompletedAt() {
        return completedAt;
    }

    public OffsetDateTime getNextRetryAt() {
        return nextRetryAt;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
