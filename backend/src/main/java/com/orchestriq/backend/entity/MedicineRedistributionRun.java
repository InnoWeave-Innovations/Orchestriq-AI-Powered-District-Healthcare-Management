
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Entity
@Table(name = "medicine_redistribution_runs")
public class MedicineRedistributionRun {

    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "redistribution_run_id", nullable = false, updatable = false)
    private UUID redistributionRunId;

    @Column(name = "demand_analysis_run_id", nullable = false, updatable = false, unique = true)
    private UUID demandAnalysisRunId;

    @Column(name = "status", nullable = false)
    private String status = STATUS_RUNNING;

    @Column(name = "recommendation_count", nullable = false)
    private Integer recommendationCount = 0;

    @Column(name = "failure_reason", columnDefinition = "text")
    private String failureReason;

    @Column(name = "started_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public MedicineRedistributionRun() {
        // Required by JPA.
    }

    public static MedicineRedistributionRun create(UUID demandAnalysisRunId) {

        if (demandAnalysisRunId == null) {
            throw new IllegalArgumentException(
                    "Demand analysis run ID is required."
            );
        }

        MedicineRedistributionRun run =
                new MedicineRedistributionRun();

        run.demandAnalysisRunId = demandAnalysisRunId;
        run.status = STATUS_RUNNING;
        run.recommendationCount = 0;

        return run;
    }

    public void markSuccess(int recommendationCount) {

        validateRunning();

        if (recommendationCount < 0) {
            throw new IllegalArgumentException(
                    "Recommendation count cannot be negative."
            );
        }

        this.recommendationCount = recommendationCount;
        this.status = STATUS_SUCCESS;
        this.completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        this.failureReason = null;
    }

    public void markFailed(String reason) {

        validateRunning();

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "Failure reason is required."
            );
        }

        this.status = STATUS_FAILED;
        this.failureReason = reason.trim();
        this.completedAt = OffsetDateTime.now(BUSINESS_ZONE);
    }

    private void validateRunning() {

        if (!STATUS_RUNNING.equals(status)) {
            throw new IllegalStateException(
                    "Only running redistribution jobs can be completed."
            );
        }
    }

    public UUID getRedistributionRunId() {
        return redistributionRunId;
    }

    public UUID getDemandAnalysisRunId() {
        return demandAnalysisRunId;
    }

    public String getStatus() {
        return status;
    }

    public Integer getRecommendationCount() {
        return recommendationCount;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public OffsetDateTime getStartedAt() {
        return startedAt;
    }

    public OffsetDateTime getCompletedAt() {
        return completedAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
