
package com.orchestriq.backend.dto;

import java.util.List;
import java.util.UUID;

public record UserContextResponse(
        UUID userId,
        String fullName,
        String email,
        String role,
        UUID roleId,
        UUID designationId,
        String designationName,
        UUID facilityId,
        String facilityName,
        List<FacilitySummary> facilities
) {
}
