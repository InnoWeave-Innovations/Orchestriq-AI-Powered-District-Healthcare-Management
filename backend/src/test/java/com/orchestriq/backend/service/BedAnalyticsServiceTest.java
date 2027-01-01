
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.analytics.BedAnalyticsSummaryResponse;
import com.orchestriq.backend.repository.BedAnalyticsRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BedAnalyticsServiceTest {

    private BedAnalyticsRepository analyticsRepository;
    private BedAnalyticsService analyticsService;

    private UUID facilityId;

    @BeforeEach
    void setUp() {
        analyticsRepository = mock(BedAnalyticsRepository.class);
        analyticsService = new BedAnalyticsService(analyticsRepository);
        facilityId = UUID.randomUUID();
    }

    @Test
    void shouldReturnCorrectDistrictBedSummary() {

        when(analyticsRepository.findFacilityBedAnalytics(null))
                .thenReturn(List.of(
                        projection(facilityId, "Adyar PHC", "GENERAL",
                                100, 40, 50, 5, 5, 2),
                        projection(facilityId, "Adyar PHC", "ICU",
                                20, 10, 8, 1, 1, 1)
                ));

        BedAnalyticsSummaryResponse response =
                analyticsService.getBedAnalytics(null);

        assertEquals(120L, response.totalBeds());
        assertEquals(50L, response.occupiedBeds());
        assertEquals(58L, response.availableBeds());
        assertEquals(6L, response.maintenanceBeds());
        assertEquals(6L, response.blockedBeds());
        assertEquals(3L, response.occupancyStatusMismatches());
        assertEquals(41.67, response.occupancyPercentage(), 0.01);

        assertEquals(1, response.facilitySummaries().size());
        assertEquals(2, response.facilitySummaries()
                .get(0).bedTypeSummaries().size());
    }

    @Test
    void shouldReturnFacilitySpecificSummary() {

        when(analyticsRepository.findFacilityBedAnalytics(facilityId))
                .thenReturn(List.of(
                        projection(facilityId, "Adyar PHC", "GENERAL",
                                100, 40, 50, 5, 5, 2)
                ));

        BedAnalyticsSummaryResponse response =
                analyticsService.getBedAnalytics(facilityId);

        assertEquals(100L, response.totalBeds());
        assertEquals(40L, response.occupiedBeds());
        assertEquals(1, response.facilitySummaries().size());
        assertEquals(facilityId,
                response.facilitySummaries().get(0).facilityId());

        verify(analyticsRepository)
                .findFacilityBedAnalytics(facilityId);
    }

    @Test
    void shouldReturnZeroSummaryWhenNoBedsExist() {

        when(analyticsRepository.findFacilityBedAnalytics(null))
                .thenReturn(List.of());

        BedAnalyticsSummaryResponse response =
                analyticsService.getBedAnalytics(null);

        assertEquals(0L, response.totalBeds());
        assertEquals(0L, response.occupiedBeds());
        assertEquals(0L, response.availableBeds());
        assertEquals(0L, response.maintenanceBeds());
        assertEquals(0L, response.blockedBeds());
        assertEquals(0L, response.occupancyStatusMismatches());
        assertEquals(0.0, response.occupancyPercentage());
        assertTrue(response.facilitySummaries().isEmpty());
    }

    @Test
    void shouldCalculateOccupancyPercentageCorrectly() {

        when(analyticsRepository.findFacilityBedAnalytics(null))
                .thenReturn(List.of(
                        projection(facilityId, "Adyar PHC", "GENERAL",
                                200, 75, 110, 10, 5, 0)
                ));

        BedAnalyticsSummaryResponse response =
                analyticsService.getBedAnalytics(null);

        assertEquals(37.5, response.occupancyPercentage(), 0.01);
    }

    @Test
    void shouldAggregateMultipleFacilitiesCorrectly() {

        UUID secondFacilityId = UUID.randomUUID();

        when(analyticsRepository.findFacilityBedAnalytics(null))
                .thenReturn(List.of(
                        projection(facilityId, "Adyar PHC", "GENERAL",
                                100, 40, 50, 5, 5, 2),
                        projection(secondFacilityId, "Chennai North PHC",
                                "GENERAL", 80, 30, 40, 5, 5, 1)
                ));

        BedAnalyticsSummaryResponse response =
                analyticsService.getBedAnalytics(null);

        assertEquals(180L, response.totalBeds());
        assertEquals(70L, response.occupiedBeds());
        assertEquals(90L, response.availableBeds());
        assertEquals(2, response.facilitySummaries().size());
        assertEquals(3L, response.occupancyStatusMismatches());
    }

    private BedAnalyticsRepository.FacilityBedAnalyticsProjection projection(
            UUID id,
            String name,
            String type,
            long total,
            long occupied,
            long available,
            long maintenance,
            long blocked,
            long mismatches
    ) {

        return new BedAnalyticsRepository.FacilityBedAnalyticsProjection() {

            @Override
            public UUID getFacilityId() {
                return id;
            }

            @Override
            public String getFacilityName() {
                return name;
            }

            @Override
            public String getBedType() {
                return type;
            }

            @Override
            public Long getTotalBeds() {
                return total;
            }

            @Override
            public Long getOccupiedBeds() {
                return occupied;
            }

            @Override
            public Long getAvailableBeds() {
                return available;
            }

            @Override
            public Long getMaintenanceBeds() {
                return maintenance;
            }

            @Override
            public Long getBlockedBeds() {
                return blocked;
            }

            @Override
            public Long getOccupancyStatusMismatches() {
                return mismatches;
            }
        };
    }
}
