package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.analytics.BedAnalyticsSummaryResponse;
import com.orchestriq.backend.repository.BedAnalyticsRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BedAnalyticsService {

    private final BedAnalyticsRepository analyticsRepository;

    public BedAnalyticsService(
            BedAnalyticsRepository analyticsRepository
    ) {
        this.analyticsRepository = analyticsRepository;
    }

    public BedAnalyticsSummaryResponse getBedAnalytics(
            UUID facilityId
    ) {

        List<BedAnalyticsRepository.FacilityBedAnalyticsProjection> rows =
                analyticsRepository.findFacilityBedAnalytics(facilityId);

        Map<UUID, FacilityAccumulator> facilityMap =
                new LinkedHashMap<>();

        for (BedAnalyticsRepository.FacilityBedAnalyticsProjection row : rows) {

            FacilityAccumulator facility = facilityMap.computeIfAbsent(
                    row.getFacilityId(),
                    id -> new FacilityAccumulator(
                            row.getFacilityId(),
                            row.getFacilityName()
                    )
            );

            long total = safe(row.getTotalBeds());
            long occupied = safe(row.getOccupiedBeds());
            long available = safe(row.getAvailableBeds());
            long maintenance = safe(row.getMaintenanceBeds());
            long blocked = safe(row.getBlockedBeds());
            long mismatches = safe(row.getOccupancyStatusMismatches());

            facility.totalBeds += total;
            facility.occupiedBeds += occupied;
            facility.availableBeds += available;
            facility.maintenanceBeds += maintenance;
            facility.blockedBeds += blocked;
            facility.mismatches += mismatches;

            facility.bedTypes.add(
                    new BedAnalyticsSummaryResponse.BedTypeSummary(
                            row.getBedType(),
                            total,
                            occupied,
                            available,
                            maintenance,
                            blocked
                    )
            );
        }

        long totalBeds = 0;
        long occupiedBeds = 0;
        long availableBeds = 0;
        long maintenanceBeds = 0;
        long blockedBeds = 0;
        long mismatches = 0;

        List<BedAnalyticsSummaryResponse.FacilityBedSummary>
                facilitySummaries = new ArrayList<>();

        for (FacilityAccumulator facility : facilityMap.values()) {

            totalBeds += facility.totalBeds;
            occupiedBeds += facility.occupiedBeds;
            availableBeds += facility.availableBeds;
            maintenanceBeds += facility.maintenanceBeds;
            blockedBeds += facility.blockedBeds;
            mismatches += facility.mismatches;

            facilitySummaries.add(
                    new BedAnalyticsSummaryResponse.FacilityBedSummary(
                            facility.facilityId,
                            facility.facilityName,
                            facility.totalBeds,
                            facility.occupiedBeds,
                            facility.availableBeds,
                            facility.maintenanceBeds,
                            facility.blockedBeds,
                            facility.mismatches,
                            percentage(
                                    facility.occupiedBeds,
                                    facility.totalBeds
                            ),
                            facility.bedTypes
                    )
            );
        }

        return new BedAnalyticsSummaryResponse(
                totalBeds,
                occupiedBeds,
                availableBeds,
                maintenanceBeds,
                blockedBeds,
                mismatches,
                percentage(occupiedBeds, totalBeds),
                facilitySummaries
        );
    }

    private long safe(Long value) {
        return value == null ? 0L : value;
    }

    private double percentage(long occupied, long total) {

        if (total == 0) {
            return 0.0;
        }

        return Math.round(
                (occupied * 10000.0) / total
        ) / 100.0;
    }

    private static class FacilityAccumulator {

        private final UUID facilityId;
        private final String facilityName;

        private long totalBeds;
        private long occupiedBeds;
        private long availableBeds;
        private long maintenanceBeds;
        private long blockedBeds;
        private long mismatches;

        private final List<BedAnalyticsSummaryResponse.BedTypeSummary>
                bedTypes = new ArrayList<>();

        private FacilityAccumulator(
                UUID facilityId,
                String facilityName
        ) {
            this.facilityId = facilityId;
            this.facilityName = facilityName;
        }
    }
}