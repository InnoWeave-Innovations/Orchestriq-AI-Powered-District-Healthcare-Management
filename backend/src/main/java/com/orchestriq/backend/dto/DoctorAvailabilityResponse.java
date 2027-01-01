
package com.orchestriq.backend.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record DoctorAvailabilityResponse(
        UUID doctorId,
        UUID facilityId,
        LocalDate startDate,
        LocalDate endDate,
        List<DailyAvailability> availability
) {

    public record DailyAvailability(
            LocalDate date,
            String status,
            List<TimeInterval> scheduledIntervals,
            List<TimeInterval> availableIntervals,
            List<TimeInterval> leaveIntervals
    ) {
    }

    public record TimeInterval(
            LocalTime startTime,
            LocalTime endTime
    ) {
    }
}
