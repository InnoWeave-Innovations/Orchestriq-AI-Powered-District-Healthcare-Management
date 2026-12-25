
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "medicine_stock_transactions", schema = "public")
public class MedicineStockTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "transaction_id", nullable = false, updatable = false)
    private UUID transactionId;

    @Column(name = "inventory_id", nullable = false)
    private UUID inventoryId;

    @Column(name = "transaction_type", nullable = false, length = 30)
    private String transactionType;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "previous_quantity", nullable = false)
    private Integer previousQuantity;

    @Column(name = "new_quantity", nullable = false)
    private Integer newQuantity;

    @Column(name = "source_type", length = 30)
    private String sourceType;

    @Column(name = "reference_number", length = 100)
    private String referenceNumber;

    @Column(name = "remarks", columnDefinition = "TEXT")
    private String remarks;

    @Column(name = "performed_by")
    private UUID performedBy;

    @Column(name = "transaction_date", nullable = false)
    private OffsetDateTime transactionDate;

    protected MedicineStockTransaction() {
    }

    public static MedicineStockTransaction create(
            UUID inventoryId,
            String transactionType,
            Integer quantity,
            Integer previousQuantity,
            Integer newQuantity,
            String sourceType,
            String referenceNumber,
            String remarks,
            UUID performedBy
    ) {

        validateTransaction(
                transactionType,
                quantity,
                previousQuantity,
                newQuantity
        );

        MedicineStockTransaction transaction =
                new MedicineStockTransaction();

        transaction.inventoryId = inventoryId;
        transaction.transactionType = transactionType;
        transaction.quantity = quantity;
        transaction.previousQuantity = previousQuantity;
        transaction.newQuantity = newQuantity;
        transaction.sourceType = sourceType;
        transaction.referenceNumber = referenceNumber;
        transaction.remarks = remarks;
        transaction.performedBy = performedBy;

        return transaction;
    }

    private static void validateTransaction(
            String transactionType,
            Integer quantity,
            Integer previousQuantity,
            Integer newQuantity
    ) {

        if (transactionType == null || transactionType.isBlank()) {
            throw new IllegalArgumentException(
                    "Transaction type is required"
            );
        }

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Transaction quantity must be greater than zero"
            );
        }

        if (previousQuantity == null || previousQuantity < 0
                || newQuantity == null || newQuantity < 0) {
            throw new IllegalArgumentException(
                    "Transaction balances cannot be negative"
            );
        }

        switch (transactionType) {
            case "STOCK_IN", "ADJUSTMENT_IN" -> {
                if (newQuantity != previousQuantity + quantity) {
                    throw new IllegalArgumentException(
                            "Invalid stock addition balance"
                    );
                }
            }

            case "STOCK_OUT", "ADJUSTMENT_OUT",
                 "EXPIRED_WRITE_OFF" -> {
                if (quantity > previousQuantity
                        || newQuantity != previousQuantity - quantity) {
                    throw new IllegalArgumentException(
                            "Invalid stock deduction balance"
                    );
                }
            }

            default -> throw new IllegalArgumentException(
                    "Invalid transaction type"
            );
        }
    }

    @PrePersist
    protected void onCreate() {
        if (transactionDate == null) {
            transactionDate = OffsetDateTime.now();
        }
    }

    public UUID getTransactionId() {
        return transactionId;
    }

    public UUID getInventoryId() {
        return inventoryId;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public Integer getPreviousQuantity() {
        return previousQuantity;
    }

    public Integer getNewQuantity() {
        return newQuantity;
    }

    public String getSourceType() {
        return sourceType;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public String getRemarks() {
        return remarks;
    }

    public UUID getPerformedBy() {
        return performedBy;
    }

    public OffsetDateTime getTransactionDate() {
        return transactionDate;
    }
}
