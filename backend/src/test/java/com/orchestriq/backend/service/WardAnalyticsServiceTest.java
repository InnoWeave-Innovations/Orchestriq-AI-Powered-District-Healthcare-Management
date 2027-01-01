
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.analytics.WardAnalyticsSummaryResponse;
import com.orchestriq.backend.repository.WardAnalyticsRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WardAnalyticsServiceTest {

    private WardAnalyticsRepository repository;
    private WardAnalyticsService service;

    private UUID facilityId;

    @BeforeEach
    void setUp() {
        repository = mock(WardAnalyticsRepository.class);
        service = new WardAnalyticsService(repository);
        facilityId = UUID.randomUUID();
    }

    @Test
    void shouldReturnCorrectWardSummary() {

        var first = projection(
                facilityId, "Adyar PHC",
                10L, 8L, 2L
        );

        when(repository.findFacilityWardAnalytics(null))
                .thenReturn(List.of(first));

        var response = service.getWardAnalytics(null);

        assertEquals(10L, response.totalWards());
        assertEquals(8L, response.activeWards());
        assertEquals(2L, response.inactiveWards());
        assertEquals(1, response.facilitySummaries().size());
    }

    @Test
    void shouldReturnFacilitySpecificSummary() {

        var first = projection(
                facilityId, "Adyar PHC",
                5L, 4L, 1L
        );

        when(repository.findFacilityWardAnalytics(facilityId))
                .thenReturn(List.of(first));

        var response = service.getWardAnalytics(facilityId);

        assertEquals(5L, response.totalWards());
        assertEquals(4L, response.activeWards());
        assertEquals(1L, response.inactiveWards());

        verify(repository).findFacilityWardAnalytics(facilityId);
    }

    @Test
    void shouldReturnZeroWhenNoWardsExist() {

        when(repository.findFacilityWardAnalytics(null))
                .thenReturn(List.of());

        var response = service.getWardAnalytics(null);

        assertEquals(0L, response.totalWards());
        assertEquals(0L, response.activeWards());
        assertEquals(0L, response.inactiveWards());
        assertTrue(response.facilitySummaries().isEmpty());
    }

    @Test
    void shouldAggregateMultipleFacilities() {

        UUID secondFacilityId = UUID.randomUUID();

        var first = projection(
                facilityId, "Adyar PHC",
                10L, 8L, 2L
        );

        var second = projection(
                secondFacilityId, "Chennai North PHC",
                6L, 5L, 1L
        );

        when(repository.findFacilityWardAnalytics(null))
                .thenReturn(List.of(first, second));

        var response = service.getWardAnalytics(null);

        assertEquals(16L, response.totalWards());
        assertEquals(13L, response.activeWards());
        assertEquals(3L, response.inactiveWards());
        assertEquals(2, response.facilitySummaries().size());
    }

    private WardAnalyticsRepository.FacilityWardAnalyticsProjection
    projection(
            UUID id,
            String name,
            Long total,
            Long active,
            Long inactive
    ) {

        var row = mock(
                WardAnalyticsRepository.FacilityWardAnalyticsProjection.class
        );

        when(row.getFacilityId()).thenReturn(id);
        when(row.getFacilityName()).thenReturn(name);
        when(row.getTotalWards()).thenReturn(total);
        when(row.getActiveWards()).thenReturn(active);
        when(row.getInactiveWards()).thenReturn(inactive);

        return row;
    }
}
