
package com.orchestriq.backend.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public class StockTransferBatchResponse {

    private UUID transferBatchId;
    private UUID transferItemId;

    private UUID sourceInventoryId;
    private UUID destinationInventoryId;

    private String batchNumber;
    private Integer dispatchedQuantity;
    private Integer receivedQuantity;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public StockTransferBatchResponse() {
    }

    public UUID getTransferBatchId() {
        return transferBatchId;
    }

    public void setTransferBatchId(UUID transferBatchId) {
        this.transferBatchId = transferBatchId;
    }

    public UUID getTransferItemId() {
        return transferItemId;
    }

    public void setTransferItemId(UUID transferItemId) {
        this.transferItemId = transferItemId;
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
