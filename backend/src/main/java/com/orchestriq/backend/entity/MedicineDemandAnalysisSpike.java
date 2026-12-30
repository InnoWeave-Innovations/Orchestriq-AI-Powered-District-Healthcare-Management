
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "medicine_demand_analysis_spikes")
public class MedicineDemandAnalysisSpike {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "spike_id", nullable = false, updatable = false)
    private UUID spikeId;

    @Column(name = "result_id", nullable = false, updatable = false)
    private UUID resultId;

    @Column(name = "consumption_date", nullable = false, updatable = false)
    private LocalDate consumptionDate;

    @Column(name = "actual_daily_consumption", nullable = false, updatable = false)
    private Long actualDailyConsumption;

    @Column(name = "average_daily_usage", nullable = false, updatable = false)
    private BigDecimal averageDailyUsage;

    @Column(name = "spike_threshold", nullable = false, updatable = false)
    private BigDecimal spikeThreshold;

    @Column(name = "excess_consumption", nullable = false, updatable = false)
    private BigDecimal excessConsumption;

    @Column(name = "consumption_transaction_count", nullable = false, updatable = false)
    private Integer consumptionTransactionCount;

    @Column(
            name = "detected_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private OffsetDateTime detectedAt;

    protected MedicineDemandAnalysisSpike() {
        // Required by JPA.
    }

    public static MedicineDemandAnalysisSpike create(
            UUID resultId,
            LocalDate consumptionDate,
            Long actualDailyConsumption,
            BigDecimal averageDailyUsage,
            BigDecimal spikeThreshold,
            BigDecimal excessConsumption,
            Integer consumptionTransactionCount
    ) {
        if (resultId == null
                || consumptionDate == null
                || actualDailyConsumption == null
                || actualDailyConsumption <= 0
                || averageDailyUsage == null
                || averageDailyUsage.signum() <= 0
                || spikeThreshold == null
                || spikeThreshold.signum() <= 0
                || excessConsumption == null
                || excessConsumption.signum() <= 0
                || consumptionTransactionCount == null
                || consumptionTransactionCount <= 0) {
            throw new IllegalArgumentException(
                    "Invalid medicine demand spike details."
            );
        }

        MedicineDemandAnalysisSpike spike =
                new MedicineDemandAnalysisSpike();

        spike.resultId = resultId;
        spike.consumptionDate = consumptionDate;
        spike.actualDailyConsumption = actualDailyConsumption;
        spike.averageDailyUsage = averageDailyUsage;
        spike.spikeThreshold = spikeThreshold;
        spike.excessConsumption = excessConsumption;
        spike.consumptionTransactionCount = consumptionTransactionCount;

        return spike;
    }

    public UUID getSpikeId() {
        return spikeId;
    }

    public UUID getResultId() {
        return resultId;
    }

    public LocalDate getConsumptionDate() {
        return consumptionDate;
    }

    public Long getActualDailyConsumption() {
        return actualDailyConsumption;
    }

    public BigDecimal getAverageDailyUsage() {
        return averageDailyUsage;
    }

    public BigDecimal getSpikeThreshold() {
        return spikeThreshold;
    }

    public BigDecimal getExcessConsumption() {
        return excessConsumption;
    }

    public Integer getConsumptionTransactionCount() {
        return consumptionTransactionCount;
    }

    public OffsetDateTime getDetectedAt() {
        return detectedAt;
    }
}
