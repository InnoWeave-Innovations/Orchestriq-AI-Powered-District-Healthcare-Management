
package com.orchestriq.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class StockTransferResponse {

    private UUID transferId;
    private String transferNumber;

    private UUID sourceFacilityId;
    private UUID destinationFacilityId;

    private String status;
    private String reason;

    private UUID requestedBy;
    private UUID approvedBy;
    private UUID dispatchedBy;
    private UUID receivedBy;

    private String approvalRemarks;
    private String dispatchRemarks;
    private String receiptRemarks;

    private OffsetDateTime requestedAt;
    private OffsetDateTime approvedAt;
    private OffsetDateTime dispatchedAt;
    private OffsetDateTime receivedAt;

    private List<TransferItemResponse> items;

    public StockTransferResponse() {
    }

    public UUID getTransferId() {
        return transferId;
    }

    public void setTransferId(UUID transferId) {
        this.transferId = transferId;
    }

    public String getTransferNumber() {
        return transferNumber;
    }

    public void setTransferNumber(String transferNumber) {
        this.transferNumber = transferNumber;
    }

    public UUID getSourceFacilityId() {
        return sourceFacilityId;
    }

    public void setSourceFacilityId(UUID sourceFacilityId) {
        this.sourceFacilityId = sourceFacilityId;
    }

    public UUID getDestinationFacilityId() {
        return destinationFacilityId;
    }

    public void setDestinationFacilityId(UUID destinationFacilityId) {
        this.destinationFacilityId = destinationFacilityId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public void setRequestedBy(UUID requestedBy) {
        this.requestedBy = requestedBy;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(UUID approvedBy) {
        this.approvedBy = approvedBy;
    }

    public UUID getDispatchedBy() {
        return dispatchedBy;
    }

    public void setDispatchedBy(UUID dispatchedBy) {
        this.dispatchedBy = dispatchedBy;
    }

    public UUID getReceivedBy() {
        return receivedBy;
    }

    public void setReceivedBy(UUID receivedBy) {
        this.receivedBy = receivedBy;
    }

    public String getApprovalRemarks() {
        return approvalRemarks;
    }

    public void setApprovalRemarks(String approvalRemarks) {
        this.approvalRemarks = approvalRemarks;
    }

    public String getDispatchRemarks() {
        return dispatchRemarks;
    }

    public void setDispatchRemarks(String dispatchRemarks) {
        this.dispatchRemarks = dispatchRemarks;
    }

    public String getReceiptRemarks() {
        return receiptRemarks;
    }

    public void setReceiptRemarks(String receiptRemarks) {
        this.receiptRemarks = receiptRemarks;
    }

    public OffsetDateTime getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(OffsetDateTime requestedAt) {
        this.requestedAt = requestedAt;
    }

    public OffsetDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(OffsetDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }

    public OffsetDateTime getDispatchedAt() {
        return dispatchedAt;
    }

    public void setDispatchedAt(OffsetDateTime dispatchedAt) {
        this.dispatchedAt = dispatchedAt;
    }

    public OffsetDateTime getReceivedAt() {
        return receivedAt;
    }

    public void setReceivedAt(OffsetDateTime receivedAt) {
        this.receivedAt = receivedAt;
    }

    public List<TransferItemResponse> getItems() {
        return items;
    }

    public void setItems(List<TransferItemResponse> items) {
        this.items = items;
    }

    // ==========================================
    // MEDICINE ITEM RESPONSE
    // ==========================================

    public static class TransferItemResponse {

        private UUID transferItemId;
        private UUID medicineId;

        private Integer requestedQuantity;
        private Integer approvedQuantity;

        private List<TransferBatchResponse> batches;

        public TransferItemResponse() {
        }

        public UUID getTransferItemId() {
            return transferItemId;
        }

        public void setTransferItemId(UUID transferItemId) {
            this.transferItemId = transferItemId;
        }

        public UUID getMedicineId() {
            return medicineId;
        }

        public void setMedicineId(UUID medicineId) {
            this.medicineId = medicineId;
        }

        public Integer getRequestedQuantity() {
            return requestedQuantity;
        }

        public void setRequestedQuantity(Integer requestedQuantity) {
            this.requestedQuantity = requestedQuantity;
        }

        public Integer getApprovedQuantity() {
            return approvedQuantity;
        }

        public void setApprovedQuantity(Integer approvedQuantity) {
            this.approvedQuantity = approvedQuantity;
        }

        public List<TransferBatchResponse> getBatches() {
            return batches;
        }

        public void setBatches(List<TransferBatchResponse> batches) {
            this.batches = batches;
        }
    }

    // ==========================================
    // TRANSFER BATCH RESPONSE
    // ==========================================

    public static class TransferBatchResponse {

        private UUID transferBatchId;

        private UUID sourceInventoryId;
        private UUID destinationInventoryId;

        private String batchNumber;

        private Integer dispatchedQuantity;
        private Integer receivedQuantity;

        private OffsetDateTime createdAt;
        private OffsetDateTime updatedAt;

        public TransferBatchResponse() {
        }

        public UUID getTransferBatchId() {
            return transferBatchId;
        }

        public void setTransferBatchId(UUID transferBatchId) {
            this.transferBatchId = transferBatchId;
        }

        public UUID getSourceInventoryId() {
            return sourceInventoryId;
        }

        public void setSourceInventoryId(UUID sourceInventoryId) {
            this.sourceInventoryId = sourceInventoryId;
        }

        public UUID getDestinationInventoryId() {
            return destinationInventoryId;
        }

        public void setDestinationInventoryId(UUID destinationInventoryId) {
            this.destinationInventoryId = destinationInventoryId;
        }

        public String getBatchNumber() {
            return batchNumber;
        }

        public void setBatchNumber(String batchNumber) {
            this.batchNumber = batchNumber;
        }

        public Integer getDispatchedQuantity() {
            return dispatchedQuantity;
        }

        public void setDispatchedQuantity(Integer dispatchedQuantity) {
            this.dispatchedQuantity = dispatchedQuantity;
        }

        public Integer getReceivedQuantity() {
            return receivedQuantity;
        }

        public void setReceivedQuantity(Integer receivedQuantity) {
            this.receivedQuantity = receivedQuantity;
        }

        public OffsetDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(OffsetDateTime createdAt) {
            this.createdAt = createdAt;
        }

        public OffsetDateTime getUpdatedAt() {
            return updatedAt;
        }

        public void setUpdatedAt(OffsetDateTime updatedAt) {
            this.updatedAt = updatedAt;
        }
    }
}
