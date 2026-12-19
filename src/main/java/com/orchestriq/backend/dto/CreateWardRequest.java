
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class CreateWardRequest {

    private UUID facilityId;

    @NotBlank(message = "Ward Name Cannot be null")
    @Size(max = 100, message = "Ward Name Cannot be Greater than 100")
    private String wardName;

    @Size(max = 2000, message = "Description Cannot be Greater than 2000")
    private String description;

    @Size(max = 50, message = "Floor Name Cannot be Greater than 50")
    private String floorName;

    public CreateWardRequest() {
    }

    public UUID getFacilityId() {
        return facilityId;
    }

    public String getWardName() {
        return wardName;
    }

    public String getDescription() {
        return description;
    }

    public String getFloorName() {
        return floorName;
    }
}
