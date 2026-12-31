
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record DoctorSpecializationRequest(

        @NotNull(message = "Doctor ID is required")
        UUID doctorId,

        @NotNull(message = "Specialization ID is required")
        UUID specializationId

) {
}
