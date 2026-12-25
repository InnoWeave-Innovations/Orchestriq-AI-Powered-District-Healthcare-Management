
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "medicine_stock_settings",
        schema = "public",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_facility_medicine_settings",
                        columnNames = {"facility_id", "medicine_id"}
                )
        }
)
public class MedicineStockSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "setting_id", nullable = false, updatable = false)
    private UUID settingId;

    @Column(name = "facility_id", nullable = false)
    private UUID facilityId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "minimum_stock_level", nullable = false)
    private Integer minimumStockLevel = 0;

    @Column(name = "reorder_level", nullable = false)
    private Integer reorderLevel = 0;

    @Column(name = "maximum_stock_level", nullable = false)
    private Integer maximumStockLevel = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected MedicineStockSettings() {
    }

    public static MedicineStockSettings create(
            UUID facilityId,
            UUID medicineId,
            Integer minimumStockLevel,
            Integer reorderLevel,
            Integer maximumStockLevel
    ) {

        validateStockLevels(
                minimumStockLevel,
                reorderLevel,
                maximumStockLevel
        );

        MedicineStockSettings settings = new MedicineStockSettings();

        settings.facilityId = facilityId;
        settings.medicineId = medicineId;
        settings.minimumStockLevel = minimumStockLevel;
        settings.reorderLevel = reorderLevel;
        settings.maximumStockLevel = maximumStockLevel;

        return settings;
    }

    public void updateStockLevels(
            Integer minimumStockLevel,
            Integer reorderLevel,
            Integer maximumStockLevel
    ) {

        validateStockLevels(
                minimumStockLevel,
                reorderLevel,
                maximumStockLevel
        );

        this.minimumStockLevel = minimumStockLevel;
        this.reorderLevel = reorderLevel;
        this.maximumStockLevel = maximumStockLevel;
    }

    private static void validateStockLevels(
            Integer minimumStockLevel,
            Integer reorderLevel,
            Integer maximumStockLevel
    ) {

        if (minimumStockLevel == null
                || reorderLevel == null
                || maximumStockLevel == null) {
            throw new IllegalArgumentException(
                    "Stock levels are required"
            );
        }

        if (minimumStockLevel < 0
                || reorderLevel < minimumStockLevel
                || maximumStockLevel < reorderLevel) {
            throw new IllegalArgumentException(
                    "Stock levels must satisfy: minimum <= reorder <= maximum"
            );
        }
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();

        if (createdAt == null) {
            createdAt = now;
        }

        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getSettingId() {
        return settingId;
    }

    public UUID getFacilityId() {
        return facilityId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public Integer getMinimumStockLevel() {
        return minimumStockLevel;
    }

    public Integer getReorderLevel() {
        return reorderLevel;
    }

    public Integer getMaximumStockLevel() {
        return maximumStockLevel;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
