
package com.orchestriq.backend.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public class BedResponse {

    private UUID bedId;
    private UUID wardId;
    private String wardName;
    private UUID facilityId;
    private String facilityName;
    private String bedNumber;
    private String bedType;
    private String description;
    private String status;
    private String occupancyStatus;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public BedResponse(
            UUID bedId,
            UUID wardId,
            String wardName,
            UUID facilityId,
            String facilityName,
            String bedNumber,
            String bedType,
            String description,
            String status,
            String occupancyStatus,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {

        this.bedId = bedId;
        this.wardId = wardId;
        this.wardName = wardName;
        this.facilityId = facilityId;
        this.facilityName = facilityName;
        this.bedNumber = bedNumber;
        this.bedType = bedType;
        this.description = description;
        this.status = status;
        this.occupancyStatus = occupancyStatus;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getBedId() { return bedId; }
    public UUID getWardId() { return wardId; }
    public String getWardName() { return wardName; }
    public UUID getFacilityId() { return facilityId; }
    public String getFacilityName() { return facilityName; }
    public String getBedNumber() { return bedNumber; }
    public String getBedType() { return bedType; }
    public String getDescription() { return description; }
    public String getStatus() { return status; }
    public String getOccupancyStatus() { return occupancyStatus; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
