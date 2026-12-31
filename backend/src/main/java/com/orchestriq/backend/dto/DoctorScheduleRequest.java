
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record DoctorScheduleRequest(

        @NotNull
        UUID doctorId,

        @NotNull
        UUID facilityId,

        @NotBlank
        @Pattern(
                regexp = "(?i)MONDAY|TUESDAY|WEDNESDAY|THURSDAY|FRIDAY|SATURDAY|SUNDAY",
                message = "Day of week must be a valid weekday"
        )
        String dayOfWeek,

        @NotNull
        LocalTime startTime,

        @NotNull
        LocalTime endTime,

        @NotNull
        LocalDate effectiveFrom,

        LocalDate effectiveUntil

) {

    @AssertTrue(message = "Start time must be earlier than end time")
    public boolean isValidTimeRange() {
        if (startTime == null || endTime == null) {
            return true;
        }
        return startTime.isBefore(endTime);
    }

    @AssertTrue(message = "Effective until must be on or after effective from")
    public boolean isValidEffectiveDateRange() {
        if (effectiveFrom == null || effectiveUntil == null) {
            return true;
        }
        return !effectiveUntil.isBefore(effectiveFrom);
    }
}
