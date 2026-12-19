package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class CreateBedRequest {

    @NotNull(message = "Ward ID Cannot be null")
    private UUID wardId;

    @NotBlank(message = "Bed Number Cannot be null")
    @Size(max = 30, message = "Bed Number Cannot be Greater than 30")
    private String bedNumber;

    @NotBlank(message = "Bed Type Cannot be null")
    @Size(max = 30, message = "Bed Type Cannot be Greater than 30")
    private String bedType;

    @Size(max = 2000, message = "Description Cannot be Greater than 2000")
    private String description;

    public CreateBedRequest() {
    }

    public UUID getWardId() {
        return wardId;
    }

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