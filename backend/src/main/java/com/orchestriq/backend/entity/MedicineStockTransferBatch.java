
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "medicine_stock_transfer_batches",
        schema = "public",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_transfer_source_batch",
                        columnNames = {
                                "transfer_item_id",
                                "source_inventory_id"
                        }
                )
        }
)
public class MedicineStockTransferBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "transfer_batch_id", nullable = false, updatable = false)
    private UUID transferBatchId;

    @Column(name = "transfer_item_id", nullable = false)
    private UUID transferItemId;

    @Column(name = "source_inventory_id", nullable = false)
    private UUID sourceInventoryId;

    @Column(name = "destination_inventory_id")
    private UUID destinationInventoryId;

    @Column(name = "dispatched_quantity", nullable = false)
    private Integer dispatchedQuantity;

    @Column(name = "received_quantity", nullable = false)
    private Integer receivedQuantity = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected MedicineStockTransferBatch() {
    }

    // ==========================================
    // CREATE TRANSFER BATCH
    // ==========================================

    public static MedicineStockTransferBatch create(
            UUID transferItemId,
            UUID sourceInventoryId,
            Integer dispatchedQuantity) {

        if (transferItemId == null || sourceInventoryId == null) {
            throw new IllegalArgumentException(
                    "Transfer item and source inventory IDs are required"
            );
        }

        if (dispatchedQuantity == null || dispatchedQuantity <= 0) {
            throw new IllegalArgumentException(
                    "Dispatched quantity must be greater than zero"
            );
        }

        MedicineStockTransferBatch batch =
                new MedicineStockTransferBatch();

        batch.transferItemId = transferItemId;
        batch.sourceInventoryId = sourceInventoryId;
        batch.dispatchedQuantity = dispatchedQuantity;
        batch.receivedQuantity = 0;

        return batch;
    }

    // ==========================================
    // CONFIRM DESTINATION RECEIPT
    // ==========================================

    public void confirmReceipt(
            UUID destinationInventoryId,
            Integer receivedQuantity) {

        if (receivedQuantity == null || receivedQuantity < 0) {
            throw new IllegalArgumentException(
                    "Received quantity cannot be negative"
            );
        }

        if (receivedQuantity > dispatchedQuantity) {
            throw new IllegalArgumentException(
                    "Received quantity cannot exceed dispatched quantity"
            );
        }

        if (receivedQuantity > 0 && destinationInventoryId == null) {
            throw new IllegalArgumentException(
                    "Destination inventory ID is required when stock is received"
            );
        }

        if (receivedQuantity == 0 && destinationInventoryId != null) {
            throw new IllegalArgumentException(
                    "Destination inventory ID must be null when no stock is received"
            );
        }

        this.destinationInventoryId = destinationInventoryId;
        this.receivedQuantity = receivedQuantity;
    }

    // ==========================================
    // TIMESTAMP MANAGEMENT
    // ==========================================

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

    // ==========================================
    // GETTERS
    // ==========================================

    public UUID getTransferBatchId() {
        return transferBatchId;
    }

    public UUID getTransferItemId() {
        return transferItemId;
    }

    public UUID getSourceInventoryId() {
        return sourceInventoryId;
    }

    public UUID getDestinationInventoryId() {
        return destinationInventoryId;
    }

    public Integer getDispatchedQuantity() {
        return dispatchedQuantity;
    }

    public Integer getReceivedQuantity() {
        return receivedQuantity;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
