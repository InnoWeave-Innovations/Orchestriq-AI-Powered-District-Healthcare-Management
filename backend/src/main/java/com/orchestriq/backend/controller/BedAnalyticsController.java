
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.analytics.BedAnalyticsSummaryResponse;
import com.orchestriq.backend.service.BedAnalyticsService;
import com.orchestriq.backend.service.MedicineDemandAnalysisAccessService;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/resource-analytics/beds")
public class BedAnalyticsController {

    private final BedAnalyticsService bedAnalyticsService;
    private final MedicineDemandAnalysisAccessService accessService;

    public BedAnalyticsController(
            BedAnalyticsService bedAnalyticsService,
            MedicineDemandAnalysisAccessService accessService
    ) {
        this.bedAnalyticsService = bedAnalyticsService;
        this.accessService = accessService;
    }

    @GetMapping
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', 'HOSPITAL_STAFF')"
    )
    public BedAnalyticsSummaryResponse getBedAnalytics(

            @RequestParam(required = false)
            UUID facilityId,

            Authentication authentication

    ) {

        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireAnalyticsViewer(userId);

        // Hospital users are restricted to their assigned facility.
        if (facilityScope != null) {

            if (facilityId != null
                    && !facilityScope.equals(facilityId)) {

                throw new AccessDeniedException(
                        "You are not authorized to access "
                                + "another facility's bed analytics."
                );
            }

            facilityId = facilityScope;
        }

        return bedAnalyticsService.getBedAnalytics(facilityId);
    }

    private UUID authenticatedUserId(
            Authentication authentication
    ) {

        if (authentication == null
                || authentication.getPrincipal() == null
                || !authentication.isAuthenticated()) {

            throw new AccessDeniedException(
                    "Authentication is required."
            );
        }

        try {

            return UUID.fromString(
                    authentication.getPrincipal().toString()
            );

        } catch (IllegalArgumentException exception) {

            throw new AccessDeniedException(
                    "Invalid authenticated user identifier."
            );
        }
    }
}
