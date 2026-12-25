
package com.orchestriq.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public class StockTransferDispatchRequest {

    @NotEmpty(message = "At least one medicine must be dispatched")
    @Valid
    private List<DispatchItem> items;

    @Size(max = 1000, message = "Remarks cannot exceed 1000 characters")
    private String remarks;

    public StockTransferDispatchRequest() {
    }

    public List<DispatchItem> getItems() {
        return items;
    }

    public void setItems(List<DispatchItem> items) {
        this.items = items;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public static class DispatchItem {

        @NotNull(message = "Transfer item ID is required")
        private UUID transferItemId;

        @NotNull(message = "Dispatch quantity is required")
        @Min(value = 1, message = "Dispatch quantity must be at least 1")
        private Integer dispatchedQuantity;

        public DispatchItem() {
        }

        public UUID getTransferItemId() {
            return transferItemId;
        }

        public void setTransferItemId(UUID transferItemId) {
            this.transferItemId = transferItemId;
        }

        public Integer getDispatchedQuantity() {
            return dispatchedQuantity;
        }

        public void setDispatchedQuantity(Integer dispatchedQuantity) {
            this.dispatchedQuantity = dispatchedQuantity;
        }
    }
}
