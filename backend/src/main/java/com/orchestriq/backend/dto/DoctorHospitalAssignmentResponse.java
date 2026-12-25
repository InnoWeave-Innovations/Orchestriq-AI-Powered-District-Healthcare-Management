
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.DoctorHospitalAssignment;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DoctorHospitalAssignmentResponse(

        UUID assignmentId,
        UUID doctorId,
        UUID facilityId,
        UUID assignedBy,
        String status,
        OffsetDateTime assignedAt,
        OffsetDateTime unassignedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt

) {

    public static DoctorHospitalAssignmentResponse from(
            DoctorHospitalAssignment assignment
    ) {

        return new DoctorHospitalAssignmentResponse(
                assignment.getAssignmentId(),
                assignment.getDoctorId(),
                assignment.getFacilityId(),
                assignment.getAssignedBy(),
                assignment.getStatus(),
                assignment.getAssignedAt(),
                assignment.getUnassignedAt(),
                assignment.getCreatedAt(),
                assignment.getUpdatedAt()
        );
    }
}
