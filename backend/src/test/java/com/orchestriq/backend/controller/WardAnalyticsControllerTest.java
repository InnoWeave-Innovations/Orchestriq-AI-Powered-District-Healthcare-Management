
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.analytics.WardAnalyticsSummaryResponse;
import com.orchestriq.backend.service.WardAnalyticsService;
import com.orchestriq.backend.service.MedicineDemandAnalysisAccessService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WardAnalyticsControllerTest {

    private WardAnalyticsService wardAnalyticsService;
    private MedicineDemandAnalysisAccessService accessService;
    private WardAnalyticsController controller;

    private UUID userId;
    private UUID facilityId;
    private UUID anotherFacilityId;

    private Authentication authentication;

    @BeforeEach
    void setUp() {

        wardAnalyticsService = mock(WardAnalyticsService.class);
        accessService = mock(MedicineDemandAnalysisAccessService.class);
        authentication = mock(Authentication.class);

        controller = new WardAnalyticsController(
                wardAnalyticsService,
                accessService
        );

        userId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
        anotherFacilityId = UUID.randomUUID();

        when(authentication.getPrincipal()).thenReturn(userId.toString());
        when(authentication.isAuthenticated()).thenReturn(true);
    }

    @Test
    void shouldReturnDistrictAnalyticsForDistrictAdmin() {

        when(accessService.requireAnalyticsViewer(userId))
                .thenReturn(null);

        WardAnalyticsSummaryResponse expected =
                mock(WardAnalyticsSummaryResponse.class);

        when(wardAnalyticsService.getWardAnalytics(null))
                .thenReturn(expected);

        WardAnalyticsSummaryResponse response =
                controller.getWardAnalytics(null, authentication);

        assertSame(expected, response);

        verify(accessService).requireAnalyticsViewer(userId);
        verify(wardAnalyticsService).getWardAnalytics(null);
    }

    @Test
    void shouldReturnFacilityAnalyticsForHospitalUser() {

        when(accessService.requireAnalyticsViewer(userId))
                .thenReturn(facilityId);

        WardAnalyticsSummaryResponse expected =
                mock(WardAnalyticsSummaryResponse.class);

        when(wardAnalyticsService.getWardAnalytics(facilityId))
                .thenReturn(expected);

        WardAnalyticsSummaryResponse response =
                controller.getWardAnalytics(null, authentication);

        assertSame(expected, response);

        verify(wardAnalyticsService).getWardAnalytics(facilityId);
    }

    @Test
    void shouldAllowHospitalUserToRequestOwnFacility() {

        when(accessService.requireAnalyticsViewer(userId))
                .thenReturn(facilityId);

        when(wardAnalyticsService.getWardAnalytics(facilityId))
                .thenReturn(mock(WardAnalyticsSummaryResponse.class));

        assertDoesNotThrow(() ->
                controller.getWardAnalytics(facilityId, authentication)
        );

        verify(wardAnalyticsService).getWardAnalytics(facilityId);
    }

    @Test
    void shouldRejectHospitalUserRequestingAnotherFacility() {

        when(accessService.requireAnalyticsViewer(userId))
                .thenReturn(facilityId);

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getWardAnalytics(
                        anotherFacilityId,
                        authentication
                )
        );

        verifyNoInteractions(wardAnalyticsService);
    }

    @Test
    void shouldRejectMissingAuthentication() {

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getWardAnalytics(null, null)
        );

        verifyNoInteractions(accessService, wardAnalyticsService);
    }

    @Test
    void shouldRejectUnauthenticatedUser() {

        when(authentication.isAuthenticated()).thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getWardAnalytics(null, authentication)
        );

        verifyNoInteractions(accessService, wardAnalyticsService);
    }

    @Test
    void shouldRejectInvalidUserIdentifier() {

        when(authentication.getPrincipal()).thenReturn("invalid-user-id");

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getWardAnalytics(null, authentication)
        );

        verifyNoInteractions(accessService, wardAnalyticsService);
    }

    @Test
    void shouldRejectWhenAccessServiceDeniesUser() {

        when(accessService.requireAnalyticsViewer(userId))
                .thenThrow(new AccessDeniedException("Access denied"));

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getWardAnalytics(null, authentication)
        );

        verifyNoInteractions(wardAnalyticsService);
    }
}
