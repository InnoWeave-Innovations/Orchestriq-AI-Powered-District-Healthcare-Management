
package com.orchestriq.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public class StockTransferRequest {

    @NotNull(message = "Source facility ID is required")
    private UUID sourceFacilityId;

    // Optional: destination facility is derived from the
    // authenticated Hospital Admin in the service layer.
    private UUID destinationFacilityId;

    @NotBlank(message = "Transfer reason is required")
    @Size(max = 1000, message = "Reason cannot exceed 1000 characters")
    private String reason;

    @NotEmpty(message = "At least one medicine is required")
    @Valid
    private List<TransferMedicineItem> items;

    public StockTransferRequest() {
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

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public List<TransferMedicineItem> getItems() {
        return items;
    }

    public void setItems(List<TransferMedicineItem> items) {
        this.items = items;
    }

    public static class TransferMedicineItem {

        @NotNull(message = "Medicine ID is required")
        private UUID medicineId;

        @NotNull(message = "Requested quantity is required")
        @jakarta.validation.constraints.Min(
                value = 1,
                message = "Requested quantity must be at least 1"
        )
        private Integer requestedQuantity;

        public TransferMedicineItem() {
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
    }
}
