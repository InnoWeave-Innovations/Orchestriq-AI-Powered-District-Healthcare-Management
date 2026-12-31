
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.Specialization;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SpecializationResponse(

        UUID specializationId,
        String specializationName,
        String description,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt

) {

    public static SpecializationResponse from(
            Specialization specialization
    ) {

        return new SpecializationResponse(
                specialization.getSpecializationId(),
                specialization.getSpecializationName(),
                specialization.getDescription(),
                specialization.getStatus(),
                specialization.getCreatedAt(),
                specialization.getUpdatedAt()
        );
    }
}
