
package com.orchestriq.backend.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public class WardResponse {

    private UUID wardId;
    private UUID facilityId;
    private String facilityName;
    private String wardName;
    private String description;
    private String floorName;
    private String status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public WardResponse() {
    }

    public WardResponse(
            UUID wardId,
            UUID facilityId,
            String facilityName,
            String wardName,
            String description,
            String floorName,
            String status,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.wardId = wardId;
        this.facilityId = facilityId;
        this.facilityName = facilityName;
        this.wardName = wardName;
        this.description = description;
        this.floorName = floorName;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getWardId() {
        return wardId;
    }

    public UUID getFacilityId() {
        return facilityId;
    }

    public String getFacilityName() {
        return facilityName;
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

    public String getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
