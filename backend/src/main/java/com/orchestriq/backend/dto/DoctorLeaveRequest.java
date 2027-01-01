
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record DoctorLeaveRequest(

        @NotNull(message = "Doctor ID is required")
        UUID doctorId,

        @NotNull(message = "Facility ID is required")
        UUID facilityId,

        @NotBlank(message = "Leave type is required")
        @Pattern(
                regexp = "(?i)FULL_DAY|PARTIAL_DAY",
                message = "Leave type must be FULL_DAY or PARTIAL_DAY"
        )
        String leaveType,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate,

        LocalTime startTime,

        LocalTime endTime,

        @NotBlank(message = "Leave reason is required")
        @Size(max = 2000, message = "Reason cannot exceed 2000 characters")
        String reason

) {

    @AssertTrue(message = "End date must be on or after start date")
    public boolean isValidDateRange() {
        if (startDate == null || endDate == null) {
            return true;
        }

        return !endDate.isBefore(startDate);
    }

    @AssertTrue(
            message = "Full-day leave must not contain start or end times"
    )
    public boolean isValidFullDayLeave() {

        if (leaveType == null
                || !"FULL_DAY".equalsIgnoreCase(leaveType)) {
            return true;
        }

        return startTime == null && endTime == null;
    }

    @AssertTrue(
            message = "Partial-day leave requires one date and valid start and end times"
    )
    public boolean isValidPartialDayLeave() {

        if (leaveType == null
                || !"PARTIAL_DAY".equalsIgnoreCase(leaveType)) {
            return true;
        }

        if (startDate == null || endDate == null
                || startTime == null || endTime == null) {
            return false;
        }

        return startDate.equals(endDate)
                && startTime.isBefore(endTime);
    }
}
