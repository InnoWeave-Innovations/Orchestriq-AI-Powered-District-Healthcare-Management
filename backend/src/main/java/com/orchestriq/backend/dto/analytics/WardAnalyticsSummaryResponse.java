
package com.orchestriq.backend.dto.analytics;

import java.util.List;
import java.util.UUID;

public record WardAnalyticsSummaryResponse(

        long totalWards,
        long activeWards,
        long inactiveWards,

        List<FacilityWardSummary> facilitySummaries

) {

    public record FacilityWardSummary(

            UUID facilityId,
            String facilityName,

            long totalWards,
            long activeWards,
            long inactiveWards

    ) {
    }
}
