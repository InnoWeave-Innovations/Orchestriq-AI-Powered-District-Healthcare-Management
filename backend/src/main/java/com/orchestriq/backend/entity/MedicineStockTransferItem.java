
package com.orchestriq.backend.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "medicine_stock_transfer_items",
        schema = "public",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_transfer_medicine",
                        columnNames = {"transfer_id", "medicine_id"}
                )
        }
)
public class MedicineStockTransferItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "transfer_item_id", nullable = false, updatable = false)
    private UUID transferItemId;

    @Column(name = "transfer_id", nullable = false)
    private UUID transferId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "requested_quantity", nullable = false)
    private Integer requestedQuantity;

    @Column(name = "approved_quantity")
    private Integer approvedQuantity;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected MedicineStockTransferItem() {
    }

    public static MedicineStockTransferItem create(
            UUID transferId,
            UUID medicineId,
            Integer requestedQuantity) {

        if (requestedQuantity == null || requestedQuantity <= 0) {
            throw new IllegalArgumentException(
                    "Requested quantity must be greater than zero"
            );
        }

        MedicineStockTransferItem item = new MedicineStockTransferItem();

        item.transferId = transferId;
        item.medicineId = medicineId;
        item.requestedQuantity = requestedQuantity;

        return item;
    }

    public void approveQuantity(Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Approved quantity must be greater than zero"
            );
        }

        if (quantity > requestedQuantity) {
            throw new IllegalArgumentException(
                    "Approved quantity cannot exceed requested quantity"
            );
        }

        this.approvedQuantity = quantity;
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();

        if (createdAt == null) {
            createdAt = now;
        }

        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getTransferItemId() {
        return transferItemId;
    }

    public UUID getTransferId() {
        return transferId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public Integer getRequestedQuantity() {
        return requestedQuantity;
    }

    public Integer getApprovedQuantity() {
        return approvedQuantity;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
