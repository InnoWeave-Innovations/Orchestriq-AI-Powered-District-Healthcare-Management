
package com.orchestriq.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public class StockTransferReceiptRequest {

    @NotEmpty(message = "At least one batch receipt is required")
    @Valid
    private List<ReceivedBatchItem> batches;

    @Size(max = 1000, message = "Remarks cannot exceed 1000 characters")
    private String remarks;

    public StockTransferReceiptRequest() {
    }

    public List<ReceivedBatchItem> getBatches() {
        return batches;
    }

    public void setBatches(List<ReceivedBatchItem> batches) {
        this.batches = batches;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public static class ReceivedBatchItem {

        @NotNull(message = "Transfer batch ID is required")
        private UUID transferBatchId;

        @NotNull(message = "Received quantity is required")
        @Min(value = 0, message = "Received quantity cannot be negative")
        private Integer receivedQuantity;

        public ReceivedBatchItem() {
        }

        public UUID getTransferBatchId() {
            return transferBatchId;
        }

        public void setTransferBatchId(UUID transferBatchId) {
            this.transferBatchId = transferBatchId;
        }

        public Integer getReceivedQuantity() {
            return receivedQuantity;
        }

        public void setReceivedQuantity(Integer receivedQuantity) {
            this.receivedQuantity = receivedQuantity;
        }
    }
}
