
package com.orchestriq.backend.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "medicine_stock_transfers", schema = "public")
public class MedicineStockTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "transfer_id", nullable = false, updatable = false)
    private UUID transferId;

    @Column(name = "transfer_number", nullable = false, unique = true, length = 50)
    private String transferNumber;

    @Column(name = "source_facility_id", nullable = false)
    private UUID sourceFacilityId;

    @Column(name = "destination_facility_id", nullable = false)
    private UUID destinationFacilityId;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "REQUESTED";

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "requested_by", nullable = false)
    private UUID requestedBy;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "dispatched_by")
    private UUID dispatchedBy;

    @Column(name = "received_by")
    private UUID receivedBy;

    @Column(name = "approval_remarks", columnDefinition = "TEXT")
    private String approvalRemarks;

    @Column(name = "dispatch_remarks", columnDefinition = "TEXT")
    private String dispatchRemarks;

    @Column(name = "receipt_remarks", columnDefinition = "TEXT")
    private String receiptRemarks;

    @Column(name = "requested_at", nullable = false)
    private OffsetDateTime requestedAt;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "dispatched_at")
    private OffsetDateTime dispatchedAt;

    @Column(name = "received_at")
    private OffsetDateTime receivedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected MedicineStockTransfer() {
    }

    public static MedicineStockTransfer create(
            String transferNumber,
            UUID sourceFacilityId,
            UUID destinationFacilityId,
            String reason,
            UUID requestedBy) {

        MedicineStockTransfer transfer = new MedicineStockTransfer();

        transfer.transferNumber = transferNumber;
        transfer.sourceFacilityId = sourceFacilityId;
        transfer.destinationFacilityId = destinationFacilityId;
        transfer.reason = reason;
        transfer.requestedBy = requestedBy;
        transfer.status = "REQUESTED";

        return transfer;
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();

        if (requestedAt == null) {
            requestedAt = now;
        }

        if (createdAt == null) {
            createdAt = now;
        }

        updatedAt = now;

        if (status == null) {
            status = "REQUESTED";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getTransferId() {
        return transferId;
    }

    public String getTransferNumber() {
        return transferNumber;
    }

    public UUID getSourceFacilityId() {
        return sourceFacilityId;
    }

    public UUID getDestinationFacilityId() {
        return destinationFacilityId;
    }

    public String getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public UUID getDispatchedBy() {
        return dispatchedBy;
    }

    public UUID getReceivedBy() {
        return receivedBy;
    }

    public String getApprovalRemarks() {
        return approvalRemarks;
    }

    public String getDispatchRemarks() {
        return dispatchRemarks;
    }

    public String getReceiptRemarks() {
        return receiptRemarks;
    }

    public OffsetDateTime getRequestedAt() {
        return requestedAt;
    }

    public OffsetDateTime getApprovedAt() {
        return approvedAt;
    }

    public OffsetDateTime getDispatchedAt() {
        return dispatchedAt;
    }

    public OffsetDateTime getReceivedAt() {
        return receivedAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setApprovedBy(UUID approvedBy) {
        this.approvedBy = approvedBy;
    }

    public void setDispatchedBy(UUID dispatchedBy) {
        this.dispatchedBy = dispatchedBy;
    }

    public void setReceivedBy(UUID receivedBy) {
        this.receivedBy = receivedBy;
    }

    public void setApprovalRemarks(String approvalRemarks) {
        this.approvalRemarks = approvalRemarks;
    }

    public void setDispatchRemarks(String dispatchRemarks) {
        this.dispatchRemarks = dispatchRemarks;
    }

    public void setReceiptRemarks(String receiptRemarks) {
        this.receiptRemarks = receiptRemarks;
    }

    public void setApprovedAt(OffsetDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }

    public void setDispatchedAt(OffsetDateTime dispatchedAt) {
        this.dispatchedAt = dispatchedAt;
    }

    public void setReceivedAt(OffsetDateTime receivedAt) {
        this.receivedAt = receivedAt;
    }
}
