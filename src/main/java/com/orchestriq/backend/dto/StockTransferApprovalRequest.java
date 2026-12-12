
package com.orchestriq.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public class StockTransferApprovalRequest {

    @NotNull(message = "Approval decision is required")
    private Boolean approved;

    @Size(max = 1000, message = "Remarks cannot exceed 1000 characters")
    private String remarks;

    @Valid
    private List<ApprovedMedicineItem> items;

    public StockTransferApprovalRequest() {
    }

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public List<ApprovedMedicineItem> getItems() {
        return items;
    }

    public void setItems(List<ApprovedMedicineItem> items) {
        this.items = items;
    }

    public static class ApprovedMedicineItem {

        @NotNull(message = "Transfer item ID is required")
        private UUID transferItemId;

        @NotNull(message = "Approved quantity is required")
        @Min(value = 1, message = "Approved quantity must be at least 1")
        private Integer approvedQuantity;

        public ApprovedMedicineItem() {
        }

        public UUID getTransferItemId() {
            return transferItemId;
        }

        public void setTransferItemId(UUID transferItemId) {
            this.transferItemId = transferItemId;
        }

        public Integer getApprovedQuantity() {
            return approvedQuantity;
        }

        public void setApprovedQuantity(Integer approvedQuantity) {
            this.approvedQuantity = approvedQuantity;
        }
    }
}
