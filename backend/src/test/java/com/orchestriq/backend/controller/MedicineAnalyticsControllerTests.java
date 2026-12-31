
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.analytics.MedicineStockSummaryResponse;
import com.orchestriq.backend.service.MedicineAnalyticsService;
import com.orchestriq.backend.service.MedicineDemandAnalysisAccessService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineAnalyticsControllerTests {

    @Mock
    private MedicineAnalyticsService analyticsService;

    @Mock
    private MedicineDemandAnalysisAccessService accessService;

    @InjectMocks
    private MedicineAnalyticsController controller;

    private UUID districtAdminId;
    private UUID hospitalAdminId;
    private UUID hospitalStaffId;

    private UUID facilityId;
    private UUID anotherFacilityId;

    @BeforeEach
    void setUp() {

        districtAdminId = UUID.randomUUID();
        hospitalAdminId = UUID.randomUUID();
        hospitalStaffId = UUID.randomUUID();

        facilityId = UUID.randomUUID();
        anotherFacilityId = UUID.randomUUID();
    }

    private UsernamePasswordAuthenticationToken authentication(
            UUID userId
    ) {
        return new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                List.of()
        );
    }

    private MedicineStockSummaryResponse emptyStockSummary() {

        return new MedicineStockSummaryResponse(
                0,
                0,
                0,
                0,
                0,
                List.of(),
                List.of()
        );
    }

    @Test
    void districtAdminCanAccessDistrictWideStockSummary() {

        when(accessService.requireAnalyticsViewer(districtAdminId))
                .thenReturn(null);

        MedicineStockSummaryResponse expected =
                emptyStockSummary();

        when(analyticsService.getStockSummary(null, null))
                .thenReturn(expected);

        MedicineStockSummaryResponse response =
                controller.getStockSummary(
                        null,
                        null,
                        authentication(districtAdminId)
                );

        assertNotNull(response);
        assertSame(expected, response);

        verify(analyticsService).getStockSummary(null, null);
    }

    @Test
    void hospitalAdminCanAccessAssignedFacilityStockSummary() {

        when(accessService.requireAnalyticsViewer(hospitalAdminId))
                .thenReturn(facilityId);

        MedicineStockSummaryResponse expected =
                emptyStockSummary();

        when(analyticsService.getStockSummary(facilityId, null))
                .thenReturn(expected);

        MedicineStockSummaryResponse response =
                controller.getStockSummary(
                        null,
                        null,
                        authentication(hospitalAdminId)
                );

        assertNotNull(response);
        assertSame(expected, response);

        verify(analyticsService)
                .getStockSummary(facilityId, null);
    }

    @Test
    void hospitalStaffCanAccessAssignedFacilityStockSummary() {

        when(accessService.requireAnalyticsViewer(hospitalStaffId))
                .thenReturn(facilityId);

        MedicineStockSummaryResponse expected =
                emptyStockSummary();

        when(analyticsService.getStockSummary(facilityId, null))
                .thenReturn(expected);

        MedicineStockSummaryResponse response =
                controller.getStockSummary(
                        null,
                        null,
                        authentication(hospitalStaffId)
                );

        assertNotNull(response);
        assertSame(expected, response);

        verify(analyticsService)
                .getStockSummary(facilityId, null);
    }

    @Test
    void hospitalAdminCannotAccessAnotherFacilityStockSummary() {

        when(accessService.requireAnalyticsViewer(hospitalAdminId))
                .thenReturn(facilityId);

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getStockSummary(
                        anotherFacilityId,
                        null,
                        authentication(hospitalAdminId)
                )
        );

        verifyNoInteractions(analyticsService);
    }

    @Test
    void hospitalStaffCannotAccessAnotherFacilityStockSummary() {

        when(accessService.requireAnalyticsViewer(hospitalStaffId))
                .thenReturn(facilityId);

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getStockSummary(
                        anotherFacilityId,
                        null,
                        authentication(hospitalStaffId)
                )
        );

        verifyNoInteractions(analyticsService);
    }
}
