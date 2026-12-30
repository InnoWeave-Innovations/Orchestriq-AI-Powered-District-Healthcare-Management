
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "medicine_inventory_daily_history",
        schema = "public"
)
public class MedicineInventoryDailyHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "history_id", nullable = false, updatable = false)
    private UUID historyId;

    @Column(name = "inventory_id", nullable = false)
    private UUID inventoryId;

    @Column(name = "history_date", nullable = false)
    private LocalDate historyDate;

    @Column(name = "inventory_classification", nullable = false, length = 20)
    private String inventoryClassification;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Column(name = "opening_quantity", nullable = false)
    private Long openingQuantity = 0L;

    @Column(name = "receipt_in_quantity", nullable = false)
    private Long receiptInQuantity = 0L;

    @Column(name = "transfer_in_quantity", nullable = false)
    private Long transferInQuantity = 0L;

    @Column(name = "adjustment_in_quantity", nullable = false)
    private Long adjustmentInQuantity = 0L;

    @Column(name = "consumption_out_quantity", nullable = false)
    private Long consumptionOutQuantity = 0L;

    @Column(name = "consumption_reversal_quantity", nullable = false)
    private Long consumptionReversalQuantity = 0L;

    @Column(name = "transfer_out_quantity", nullable = false)
    private Long transferOutQuantity = 0L;

    @Column(name = "adjustment_out_quantity", nullable = false)
    private Long adjustmentOutQuantity = 0L;

    @Column(name = "expired_write_off_quantity", nullable = false)
    private Long expiredWriteOffQuantity = 0L;

    @Column(name = "reversal_in_quantity", nullable = false)
    private Long reversalInQuantity = 0L;

    @Column(name = "reversal_out_quantity", nullable = false)
    private Long reversalOutQuantity = 0L;

    @Column(name = "closing_quantity", nullable = false)
    private Long closingQuantity = 0L;

    @Column(name = "peak_quantity", nullable = false)
    private Long peakQuantity = 0L;

    @Column(name = "test_in_quantity", nullable = false)
    private Long testInQuantity = 0L;

    @Column(name = "test_out_quantity", nullable = false)
    private Long testOutQuantity = 0L;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    public MedicineInventoryDailyHistory() {
    }

    public UUID getHistoryId() {
        return historyId;
    }

    public UUID getInventoryId() {
        return inventoryId;
    }

    public void setInventoryId(UUID inventoryId) {
        this.inventoryId = inventoryId;
    }

    public LocalDate getHistoryDate() {
        return historyDate;
    }

    public void setHistoryDate(LocalDate historyDate) {
        this.historyDate = historyDate;
    }

    public String getInventoryClassification() {
        return inventoryClassification;
    }

    public void setInventoryClassification(String inventoryClassification) {
        this.inventoryClassification = inventoryClassification;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public Long getOpeningQuantity() {
        return openingQuantity;
    }

    public void setOpeningQuantity(Long openingQuantity) {
        this.openingQuantity = openingQuantity;
    }

    public Long getReceiptInQuantity() {
        return receiptInQuantity;
    }

    public void setReceiptInQuantity(Long receiptInQuantity) {
        this.receiptInQuantity = receiptInQuantity;
    }

    public Long getTransferInQuantity() {
        return transferInQuantity;
    }

    public void setTransferInQuantity(Long transferInQuantity) {
        this.transferInQuantity = transferInQuantity;
    }

    public Long getAdjustmentInQuantity() {
        return adjustmentInQuantity;
    }

    public void setAdjustmentInQuantity(Long adjustmentInQuantity) {
        this.adjustmentInQuantity = adjustmentInQuantity;
    }

    public Long getConsumptionOutQuantity() {
        return consumptionOutQuantity;
    }

    public void setConsumptionOutQuantity(Long consumptionOutQuantity) {
        this.consumptionOutQuantity = consumptionOutQuantity;
    }

    public Long getConsumptionReversalQuantity() {
        return consumptionReversalQuantity;
    }

    public void setConsumptionReversalQuantity(Long consumptionReversalQuantity) {
        this.consumptionReversalQuantity = consumptionReversalQuantity;
    }

    public Long getTransferOutQuantity() {
        return transferOutQuantity;
    }

    public void setTransferOutQuantity(Long transferOutQuantity) {
        this.transferOutQuantity = transferOutQuantity;
    }

    public Long getAdjustmentOutQuantity() {
        return adjustmentOutQuantity;
    }

    public void setAdjustmentOutQuantity(Long adjustmentOutQuantity) {
        this.adjustmentOutQuantity = adjustmentOutQuantity;
    }

    public Long getExpiredWriteOffQuantity() {
        return expiredWriteOffQuantity;
    }

    public void setExpiredWriteOffQuantity(Long expiredWriteOffQuantity) {
        this.expiredWriteOffQuantity = expiredWriteOffQuantity;
    }

    public Long getReversalInQuantity() {
        return reversalInQuantity;
    }

    public void setReversalInQuantity(Long reversalInQuantity) {
        this.reversalInQuantity = reversalInQuantity;
    }

    public Long getReversalOutQuantity() {
        return reversalOutQuantity;
    }

    public void setReversalOutQuantity(Long reversalOutQuantity) {
        this.reversalOutQuantity = reversalOutQuantity;
    }

    public Long getClosingQuantity() {
        return closingQuantity;
    }

    public void setClosingQuantity(Long closingQuantity) {
        this.closingQuantity = closingQuantity;
    }

    public Long getPeakQuantity() {
        return peakQuantity;
    }

    public void setPeakQuantity(Long peakQuantity) {
        if (peakQuantity == null || peakQuantity < 0) {
            throw new IllegalArgumentException(
                    "Peak quantity cannot be null or negative"
            );
        }

        this.peakQuantity = peakQuantity;
    }

    public Long getTestInQuantity() {
        return testInQuantity;
    }

    public void setTestInQuantity(Long testInQuantity) {
        this.testInQuantity = testInQuantity;
    }

    public Long getTestOutQuantity() {
        return testOutQuantity;
    }

    public void setTestOutQuantity(Long testOutQuantity) {
        this.testOutQuantity = testOutQuantity;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
