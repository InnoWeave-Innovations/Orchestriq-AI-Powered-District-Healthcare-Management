
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UpdateBedRequest {

    @NotBlank(message = "Bed number is required")
    @Size(max = 30, message = "Bed number cannot exceed 30 characters")
    private String bedNumber;

    @NotBlank(message = "Bed type is required")
    @Size(max = 30, message = "Bed type cannot exceed 30 characters")
    private String bedType;

    @Size(max = 2000, message = "Description cannot exceed 2000 characters")
    private String description;

    public String getBedNumber() {
        return bedNumber;
    }

    public String getBedType() {
        return bedType;
    }

    public String getDescription() {
        return description;
    }
}
