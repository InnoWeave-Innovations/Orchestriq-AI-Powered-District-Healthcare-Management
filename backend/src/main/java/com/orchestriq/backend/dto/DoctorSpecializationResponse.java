
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.DoctorSpecialization;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DoctorSpecializationResponse(

        UUID doctorSpecializationId,

        UUID doctorId,

        UUID specializationId,

        UUID assignedBy,

        String status,

        OffsetDateTime createdAt,

        OffsetDateTime updatedAt

) {

    public static DoctorSpecializationResponse from(
            DoctorSpecialization mapping
    ) {
        return new DoctorSpecializationResponse(
                mapping.getDoctorSpecializationId(),
                mapping.getDoctorId(),
                mapping.getSpecializationId(),
                mapping.getAssignedBy(),
                mapping.getStatus(),
                mapping.getCreatedAt(),
                mapping.getUpdatedAt()
        );
    }
}
