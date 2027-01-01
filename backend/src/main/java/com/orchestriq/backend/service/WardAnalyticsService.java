
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.analytics.WardAnalyticsSummaryResponse;
import com.orchestriq.backend.repository.WardAnalyticsRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class WardAnalyticsService {

    private final WardAnalyticsRepository analyticsRepository;

    public WardAnalyticsService(
            WardAnalyticsRepository analyticsRepository
    ) {
        this.analyticsRepository = analyticsRepository;
    }

    public WardAnalyticsSummaryResponse getWardAnalytics(
            UUID facilityId
    ) {

        List<WardAnalyticsRepository.FacilityWardAnalyticsProjection> rows =
                analyticsRepository.findFacilityWardAnalytics(facilityId);

        long totalWards = 0;
        long activeWards = 0;
        long inactiveWards = 0;

        List<WardAnalyticsSummaryResponse.FacilityWardSummary>
                facilitySummaries = new ArrayList<>();

        for (WardAnalyticsRepository.FacilityWardAnalyticsProjection row : rows) {

            long total = safe(row.getTotalWards());
            long active = safe(row.getActiveWards());
            long inactive = safe(row.getInactiveWards());

            totalWards += total;
            activeWards += active;
            inactiveWards += inactive;

            facilitySummaries.add(
                    new WardAnalyticsSummaryResponse.FacilityWardSummary(
                            row.getFacilityId(),
                            row.getFacilityName(),
                            total,
                            active,
                            inactive
                    )
            );
        }

        return new WardAnalyticsSummaryResponse(
                totalWards,
                activeWards,
                inactiveWards,
                facilitySummaries
        );
    }

    private long safe(Long value) {
        return value == null ? 0L : value;
    }
}
