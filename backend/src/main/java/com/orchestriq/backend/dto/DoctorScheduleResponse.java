
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.DoctorSchedule;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

public record DoctorScheduleResponse(
        UUID scheduleId,
        UUID doctorId,
        UUID facilityId,
        String dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        LocalDate effectiveFrom,
        LocalDate effectiveUntil,
        String status,
        UUID createdBy,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static DoctorScheduleResponse from(DoctorSchedule schedule) {

        return new DoctorScheduleResponse(
                schedule.getScheduleId(),
                schedule.getDoctorId(),
                schedule.getFacilityId(),
                schedule.getDayOfWeek(),
                schedule.getStartTime(),
                schedule.getEndTime(),
                schedule.getEffectiveFrom(),
                schedule.getEffectiveUntil(),
                schedule.getStatus(),
                schedule.getCreatedBy(),
                schedule.getCreatedAt(),
                schedule.getUpdatedAt()
        );
    }
}
