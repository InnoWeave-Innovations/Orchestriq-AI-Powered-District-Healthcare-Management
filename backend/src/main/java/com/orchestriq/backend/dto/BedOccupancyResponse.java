
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.BedOccupancyRecord;

import java.time.OffsetDateTime;
import java.util.UUID;

public record BedOccupancyResponse(

        UUID occupancyId,

        UUID bedId,
        String bedNumber,

        UUID wardId,
        String wardName,

        UUID facilityId,
        String facilityName,

        String status,

        OffsetDateTime occupiedFrom,
        OffsetDateTime releasedAt,

        UUID recordedBy,
        UUID releasedBy,

        OffsetDateTime createdAt,
        OffsetDateTime updatedAt

) {

    public static BedOccupancyResponse from(
            BedOccupancyRecord record
    ) {

        var bed = record.getBed();
        var ward = bed.getWard();
        var facility = ward.getFacility();

        return new BedOccupancyResponse(
                record.getOccupancyId(),

                bed.getBedId(),
                bed.getBedNumber(),

                ward.getWardId(),
                ward.getWardName(),

                facility.getFacilityId(),
                facility.getFacilityName(),

                record.getStatus(),

                record.getOccupiedFrom(),
                record.getReleasedAt(),

                record.getRecordedBy(),
                record.getReleasedBy(),

                record.getCreatedAt(),
                record.getUpdatedAt()
        );
    }
}
