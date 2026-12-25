package com.orchestriq.backend.dto;

import java.util.UUID;

public record FacilitySummary(
        UUID facilityId,
        String facilityName
) {
}