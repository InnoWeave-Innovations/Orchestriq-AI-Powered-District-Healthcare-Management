
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.DoctorLeave;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

public record DoctorLeaveResponse(

        UUID leaveId,
        UUID doctorId,
        UUID facilityId,

        String leaveType,

        LocalDate startDate,
        LocalDate endDate,

        LocalTime startTime,
        LocalTime endTime,

        String reason,
        String status,

        UUID requestedBy,
        UUID reviewedBy,

        OffsetDateTime reviewedAt,
        String reviewRemarks,

        OffsetDateTime createdAt,
        OffsetDateTime updatedAt

) {

    public static DoctorLeaveResponse from(DoctorLeave leave) {

        return new DoctorLeaveResponse(
                leave.getLeaveId(),
                leave.getDoctorId(),
                leave.getFacilityId(),
                leave.getLeaveType(),
                leave.getStartDate(),
                leave.getEndDate(),
                leave.getStartTime(),
                leave.getEndTime(),
                leave.getReason(),
                leave.getStatus(),
                leave.getRequestedBy(),
                leave.getReviewedBy(),
                leave.getReviewedAt(),
                leave.getReviewRemarks(),
                leave.getCreatedAt(),
                leave.getUpdatedAt()
        );
    }
}
