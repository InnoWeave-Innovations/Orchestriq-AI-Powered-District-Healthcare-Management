
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "medicine_demand_analysis_results")
public class MedicineDemandAnalysisResult {

    // =========================================================
    // STATUS CONSTANTS
    // =========================================================

    public static final String STATUS_SUFFICIENT_DATA =
            "SUFFICIENT_DATA";

    public static final String STATUS_INSUFFICIENT_DATA =
            "INSUFFICIENT_DATA";

    public static final String RISK_CRITICAL = "CRITICAL";
    public static final String RISK_HIGH = "HIGH";
    public static final String RISK_MEDIUM = "MEDIUM";
    public static final String RISK_LOW = "LOW";
    public static final String RISK_UNDETERMINED = "UNDETERMINED";

    public static final String SPIKE_DETECTED = "DETECTED";
    public static final String SPIKE_NOT_DETECTED = "NOT_DETECTED";
    public static final String SPIKE_NOT_EVALUABLE = "NOT_EVALUABLE";

    public static final String STOCK_SETTINGS_CONFIGURED =
            "CONFIGURED";

    public static final String STOCK_SETTINGS_NOT_CONFIGURED =
            "NOT_CONFIGURED";

    // =========================================================
    // PRIMARY KEY
    // =========================================================

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "result_id", nullable = false, updatable = false)
    private UUID resultId;

    // =========================================================
    // FOREIGN KEY REFERENCES
    // =========================================================

    @Column(name = "run_id", nullable = false, updatable = false)
    private UUID runId;

    @Column(name = "facility_id", nullable = false, updatable = false)
    private UUID facilityId;

    @Column(name = "medicine_id", nullable = false, updatable = false)
    private UUID medicineId;

    // =========================================================
    // HISTORICAL CONSUMPTION
    // =========================================================

    @Column(name = "total_historical_consumption", nullable = false)
    private Long totalHistoricalConsumption = 0L;

    @Column(name = "observation_period_days", nullable = false)
    private Integer observationPeriodDays = 0;

    @Column(name = "available_days", nullable = false)
    private Integer availableDays = 0;

    // =========================================================
    // DEMAND FORECAST METRICS
    // =========================================================

    @Column(name = "average_daily_usage")
    private BigDecimal averageDailyUsage;

    @Column(name = "expected_demand")
    private BigDecimal expectedDemand;

    // =========================================================
    // STOCK METRICS
    // =========================================================

    @Column(name = "usable_stock", nullable = false)
    private Long usableStock = 0L;

    @Column(name = "days_of_stock")
    private BigDecimal daysOfStock;

    // =========================================================
    // STOCK SETTINGS SNAPSHOT
    // =========================================================

    @Column(name = "minimum_stock_level")
    private Integer minimumStockLevel;

    @Column(name = "reorder_level")
    private Integer reorderLevel;

    @Column(name = "maximum_stock_level")
    private Integer maximumStockLevel;

    @Column(name = "stock_settings_status", nullable = false)
    private String stockSettingsStatus;

    // =========================================================
    // ANALYSIS RESULTS
    // =========================================================

    @Column(name = "risk_level", nullable = false)
    private String riskLevel;

    @Column(name = "spike_status", nullable = false)
    private String spikeStatus;

    @Column(name = "analysis_status", nullable = false)
    private String analysisStatus;

    @Column(name = "zero_stock_warning", nullable = false)
    private boolean zeroStockWarning = false;

    // =========================================================
    // AUDIT TIMESTAMP
    // =========================================================

    @Column(
            name = "analyzed_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private OffsetDateTime analyzedAt;

    // =========================================================
    // CONSTRUCTORS
    // =========================================================

    public MedicineDemandAnalysisResult() {
        // Required by JPA and service-layer result creation.
    }

    // =========================================================
    // GETTERS AND SETTERS
    // =========================================================

    public UUID getResultId() {
        return resultId;
    }

    public UUID getRunId() {
        return runId;
    }

    public void setRunId(UUID runId) {
        this.runId = runId;
    }

    public UUID getFacilityId() {
        return facilityId;
    }

    public void setFacilityId(UUID facilityId) {
        this.facilityId = facilityId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public void setMedicineId(UUID medicineId) {
        this.medicineId = medicineId;
    }

    public Long getTotalHistoricalConsumption() {
        return totalHistoricalConsumption;
    }

    public void setTotalHistoricalConsumption(Long value) {
        this.totalHistoricalConsumption = value;
    }

    public Integer getObservationPeriodDays() {
        return observationPeriodDays;
    }

    public void setObservationPeriodDays(Integer value) {
        this.observationPeriodDays = value;
    }

    public Integer getAvailableDays() {
        return availableDays;
    }

    public void setAvailableDays(Integer value) {
        this.availableDays = value;
    }

    public BigDecimal getAverageDailyUsage() {
        return averageDailyUsage;
    }

    public void setAverageDailyUsage(BigDecimal value) {
        this.averageDailyUsage = value;
    }

    public BigDecimal getExpectedDemand() {
        return expectedDemand;
    }

    public void setExpectedDemand(BigDecimal value) {
        this.expectedDemand = value;
    }

    public Long getUsableStock() {
        return usableStock;
    }

    public void setUsableStock(Long value) {
        this.usableStock = value;
    }

    public BigDecimal getDaysOfStock() {
        return daysOfStock;
    }

    public void setDaysOfStock(BigDecimal value) {
        this.daysOfStock = value;
    }

    public Integer getMinimumStockLevel() {
        return minimumStockLevel;
    }

    public void setMinimumStockLevel(Integer value) {
        this.minimumStockLevel = value;
    }

    public Integer getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(Integer value) {
        this.reorderLevel = value;
    }

    public Integer getMaximumStockLevel() {
        return maximumStockLevel;
    }

    public void setMaximumStockLevel(Integer value) {
        this.maximumStockLevel = value;
    }

    public String getStockSettingsStatus() {
        return stockSettingsStatus;
    }

    public void setStockSettingsStatus(String value) {
        this.stockSettingsStatus = value;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String value) {
        this.riskLevel = value;
    }

    public String getSpikeStatus() {
        return spikeStatus;
    }

    public void setSpikeStatus(String value) {
        this.spikeStatus = value;
    }

    public String getAnalysisStatus() {
        return analysisStatus;
    }

    public void setAnalysisStatus(String value) {
        this.analysisStatus = value;
    }

    public boolean isZeroStockWarning() {
        return zeroStockWarning;
    }

    public void setZeroStockWarning(boolean zeroStockWarning) {
        this.zeroStockWarning = zeroStockWarning;
    }

    public OffsetDateTime getAnalyzedAt() {
        return analyzedAt;
    }
}
