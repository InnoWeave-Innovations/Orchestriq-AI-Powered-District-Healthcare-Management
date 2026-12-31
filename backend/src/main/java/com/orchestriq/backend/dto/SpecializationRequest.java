
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SpecializationRequest(

        @NotBlank(message = "Specialization name is required")
        @Size(
                max = 100,
                message = "Specialization name must not exceed 100 characters"
        )
        String specializationName,

        @Size(
                max = 2000,
                message = "Description must not exceed 2000 characters"
        )
        String description

) {
}
