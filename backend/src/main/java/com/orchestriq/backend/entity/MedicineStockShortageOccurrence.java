package com.orchestriq.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Entity
@Table(name = "medicine_stock_shortage_occurrences", schema = "public")
public class MedicineStockShortageOccurrence {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_RECOVERED = "RECOVERED";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "occurrence_id", nullable = false, updatable = false)
    private UUID occurrenceId;

    @Column(name = "facility_id", nullable = false, updatable = false)
    private UUID facilityId;

    @Column(name = "medicine_id", nullable = false, updatable = false)
    private UUID medicineId;

    @Column(name = "reorder_level", nullable = false)
    private Integer reorderLevel;

    @Column(name = "latest_usable_stock", nullable = false)
    private Integer latestUsableStock;

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Column(name = "first_detected_at", nullable = false, updatable = false)
    private OffsetDateTime firstDetectedAt;

    @Column(name = "last_updated_at", nullable = false)
    private OffsetDateTime lastUpdatedAt;

    @Column(name = "recovered_at")
    private OffsetDateTime recoveredAt;

    protected MedicineStockShortageOccurrence() {
    }

    public static MedicineStockShortageOccurrence create(
            UUID facilityId,
            UUID medicineId,
            int reorderLevel,
            int usableStock
    ) {
        if (facilityId == null || medicineId == null) {
            throw new IllegalArgumentException("Facility and medicine are required");
        }
        if (reorderLevel < 0 || usableStock < 0 || usableStock >= reorderLevel) {
            throw new IllegalArgumentException("A shortage occurrence requires stock below a non-negative reorder level");
        }

        OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        MedicineStockShortageOccurrence occurrence = new MedicineStockShortageOccurrence();
        occurrence.facilityId = facilityId;
        occurrence.medicineId = medicineId;
        occurrence.reorderLevel = reorderLevel;
        occurrence.latestUsableStock = usableStock;
        occurrence.status = STATUS_ACTIVE;
        occurrence.firstDetectedAt = now;
        occurrence.lastUpdatedAt = now;
        return occurrence;
    }

    public void updateActiveStock(int reorderLevel, int usableStock) {
        if (!STATUS_ACTIVE.equals(status)) {
            throw new IllegalStateException("Only active shortage occurrences can be updated");
        }
        if (reorderLevel < 0 || usableStock < 0 || usableStock >= reorderLevel) {
            throw new IllegalArgumentException("Updated shortage stock must remain below the reorder level");
        }
        this.reorderLevel = reorderLevel;
        this.latestUsableStock = usableStock;
        this.lastUpdatedAt = OffsetDateTime.now(BUSINESS_ZONE);
    }

    public void recover(int reorderLevel, int usableStock) {
        if (!STATUS_ACTIVE.equals(status)) {
            throw new IllegalStateException("Only active shortage occurrences can recover");
        }
        if (reorderLevel < 0 || usableStock < reorderLevel) {
            throw new IllegalArgumentException("Recovery requires stock at or above the reorder level");
        }
        OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        this.reorderLevel = reorderLevel;
        this.latestUsableStock = usableStock;
        this.status = STATUS_RECOVERED;
        this.lastUpdatedAt = now;
        this.recoveredAt = now;
    }

    public UUID getOccurrenceId() { return occurrenceId; }
    public UUID getFacilityId() { return facilityId; }
    public UUID getMedicineId() { return medicineId; }
    public Integer getReorderLevel() { return reorderLevel; }
    public Integer getLatestUsableStock() { return latestUsableStock; }
    public String getStatus() { return status; }
    public OffsetDateTime getFirstDetectedAt() { return firstDetectedAt; }
    public OffsetDateTime getLastUpdatedAt() { return lastUpdatedAt; }
    public OffsetDateTime getRecoveredAt() { return recoveredAt; }
}
