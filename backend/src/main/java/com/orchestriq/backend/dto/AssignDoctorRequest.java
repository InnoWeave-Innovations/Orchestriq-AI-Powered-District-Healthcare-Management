
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignDoctorRequest(

        @NotNull(message = "Doctor ID is required")
        UUID doctorId,

        @NotNull(message = "Facility ID is required")
        UUID facilityId

) {
}
