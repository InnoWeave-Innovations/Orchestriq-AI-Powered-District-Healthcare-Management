
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DoctorLeaveReviewRequest(

        @NotBlank(message = "Review decision is required")
        @Pattern(
                regexp = "APPROVED|REJECTED",
                message = "Decision must be APPROVED or REJECTED"
        )
        String decision,

        @Size(
                max = 2000,
                message = "Review remarks cannot exceed 2000 characters"
        )
        String remarks

) {
}
