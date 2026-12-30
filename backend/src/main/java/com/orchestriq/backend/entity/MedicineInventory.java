
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "medicine_inventory",
        schema = "public",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_facility_medicine_batch",
                        columnNames = {
                                "facility_id",
                                "medicine_id",
                                "batch_number"
                        }
                )
        }
)
public class MedicineInventory {

    public static final String CLASSIFICATION_OPERATIONAL = "OPERATIONAL";
    public static final String CLASSIFICATION_TEST = "TEST";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "inventory_id", nullable = false, updatable = false)
    private UUID inventoryId;

    @Column(name = "facility_id", nullable = false)
    private UUID facilityId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "batch_number", nullable = false, length = 100)
    private String batchNumber;

    @Column(name = "manufacturing_date", nullable = false)
    private LocalDate manufacturingDate;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Column(name = "received_quantity", nullable = false)
    private Integer receivedQuantity;

    @Column(name = "available_quantity", nullable = false)
    private Integer availableQuantity;

    @Column(name = "inventory_classification", nullable = false, length = 20)
    private String inventoryClassification;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected MedicineInventory() {
    }

    // =========================================================
    // CREATE INVENTORY - EXISTING COMPATIBLE METHOD
    // Defaults to OPERATIONAL.
    // =========================================================

    public static MedicineInventory create(
            UUID facilityId,
            UUID medicineId,
            String batchNumber,
            LocalDate manufacturingDate,
            LocalDate expiryDate,
            Integer quantity,
            UUID createdBy
    ) {
        return create(
                facilityId,
                medicineId,
                batchNumber,
                manufacturingDate,
                expiryDate,
                quantity,
                CLASSIFICATION_OPERATIONAL,
                createdBy
        );
    }

    // =========================================================
    // CREATE INVENTORY - CLASSIFICATION-AWARE METHOD
    // =========================================================

    public static MedicineInventory create(
            UUID facilityId,
            UUID medicineId,
            String batchNumber,
            LocalDate manufacturingDate,
            LocalDate expiryDate,
            Integer quantity,
            String inventoryClassification,
            UUID createdBy
    ) {

        if (facilityId == null || medicineId == null) {
            throw new IllegalArgumentException(
                    "Facility and medicine are required"
            );
        }

        if (batchNumber == null || batchNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Batch number is required"
            );
        }

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Received quantity must be greater than zero"
            );
        }

        if (manufacturingDate == null || expiryDate == null
                || !expiryDate.isAfter(manufacturingDate)) {
            throw new IllegalArgumentException(
                    "Expiry date must be after manufacturing date"
            );
        }

        validateClassification(inventoryClassification);

        MedicineInventory inventory = new MedicineInventory();

        inventory.facilityId = facilityId;
        inventory.medicineId = medicineId;
        inventory.batchNumber = batchNumber;
        inventory.manufacturingDate = manufacturingDate;
        inventory.expiryDate = expiryDate;
        inventory.receivedQuantity = quantity;
        inventory.availableQuantity = quantity;
        inventory.inventoryClassification = inventoryClassification;
        inventory.createdBy = createdBy;

        return inventory;
    }

    // =========================================================
    // CLASSIFICATION VALIDATION
    // =========================================================

    private static void validateClassification(String classification) {

        if (!CLASSIFICATION_OPERATIONAL.equals(classification)
                && !CLASSIFICATION_TEST.equals(classification)) {

            throw new IllegalArgumentException(
                    "Inventory classification must be OPERATIONAL or TEST"
            );
        }
    }

    // =========================================================
    // TIMESTAMP MANAGEMENT
    // =========================================================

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

    // =========================================================
    // STOCK RECEIPT
    // =========================================================

    public void receiveStock(Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Received quantity must be greater than zero"
            );
        }

        this.receivedQuantity = Math.addExact(
                this.receivedQuantity,
                quantity
        );

        this.availableQuantity = Math.addExact(
                this.availableQuantity,
                quantity
        );
    }

    // =========================================================
    // STOCK ISSUANCE
    // =========================================================

    public void deductStock(Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Deduction quantity must be greater than zero"
            );
        }

        if (quantity > this.availableQuantity) {
            throw new IllegalArgumentException(
                    "Insufficient available stock"
            );
        }

        this.availableQuantity -= quantity;
    }

    // =========================================================
    // STOCK ADJUSTMENT - INCREASE
    // =========================================================

    public void adjustStockIn(Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Adjustment quantity must be greater than zero"
            );
        }

        this.availableQuantity = Math.addExact(
                this.availableQuantity,
                quantity
        );
    }

    // =========================================================
    // STOCK ADJUSTMENT - DECREASE
    // =========================================================

    public void adjustStockOut(Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Adjustment quantity must be greater than zero"
            );
        }

        if (quantity > this.availableQuantity) {
            throw new IllegalArgumentException(
                    "Adjustment quantity cannot exceed available stock"
            );
        }

        this.availableQuantity -= quantity;
    }

    // =========================================================
    // GETTERS
    // =========================================================

    public UUID getInventoryId() {
        return inventoryId;
    }

    public UUID getFacilityId() {
        return facilityId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public String getBatchNumber() {
        return batchNumber;
    }

    public LocalDate getManufacturingDate() {
        return manufacturingDate;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public Integer getReceivedQuantity() {
        return receivedQuantity;
    }

    public Integer getAvailableQuantity() {
        return availableQuantity;
    }

    public String getInventoryClassification() {
        return inventoryClassification;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
