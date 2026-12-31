package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.analytics.*;

import com.orchestriq.backend.service.MedicineAnalyticsService;
import com.orchestriq.backend.service.MedicineDemandAnalysisAccessService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/medicine-analytics")
public class MedicineAnalyticsController {

    private final MedicineAnalyticsService analyticsService;

    private final MedicineDemandAnalysisAccessService accessService;

    public MedicineAnalyticsController(
            MedicineAnalyticsService analyticsService,
            MedicineDemandAnalysisAccessService accessService
    ) {
        this.analyticsService = analyticsService;
        this.accessService = accessService;
    }

    // =========================================================
    // STOCK SUMMARY
    // =========================================================

    @GetMapping("/stock-summary")
    public MedicineStockSummaryResponse getStockSummary(

            @RequestParam(required = false)
            UUID facilityId,

            @RequestParam(required = false)
            UUID medicineId,

            Authentication authentication

    ) {

        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireAnalyticsViewer(userId);

        // Hospital users cannot access another facility.
        if (facilityScope != null) {

            if (facilityId != null
                    && !facilityScope.equals(facilityId)) {

                throw new AccessDeniedException(
                        "You are not authorized to access "
                                + "another facility's analytics."
                );
            }

            facilityId = facilityScope;
        }

        return analyticsService.getStockSummary(
                facilityId,
                medicineId
        );
    }

    // =========================================================
// EXPIRY SUMMARY
// =========================================================

    @GetMapping("/expiry-summary")
    public MedicineExpirySummaryResponse getExpirySummary(

            @RequestParam(required = false)
            UUID facilityId,

            @RequestParam(required = false)
            UUID medicineId,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size,

            Authentication authentication

    ) {

        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireAnalyticsViewer(userId);

        if (facilityScope != null) {

            if (facilityId != null
                    && !facilityScope.equals(facilityId)) {

                throw new AccessDeniedException(
                        "You are not authorized to access "
                                + "another facility's analytics."
                );
            }

            facilityId = facilityScope;
        }

        return analyticsService.getExpirySummary(
                facilityId,
                medicineId,
                page,
                size
        );
    }

    // =========================================================
// CONSUMPTION TRENDS
// =========================================================

    @GetMapping("/consumption-trends")
    public MedicineConsumptionTrendResponse getConsumptionTrends(

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @RequestParam(required = false)
            UUID facilityId,

            @RequestParam(required = false)
            UUID medicineId,

            Authentication authentication

    ) {

        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireAnalyticsViewer(userId);

        if (facilityScope != null) {

            if (facilityId != null
                    && !facilityScope.equals(facilityId)) {

                throw new AccessDeniedException(
                        "You are not authorized to access "
                                + "another facility's analytics."
                );
            }

            facilityId = facilityScope;
        }

        return analyticsService.getConsumptionTrends(
                startDate,
                endDate,
                facilityId,
                medicineId
        );
    }

    @GetMapping("/stock-movement-trends")
    public ResponseEntity<MedicineStockMovementTrendResponse>
    getStockMovementTrends(

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @RequestParam(required = false)
            UUID facilityId,

            @RequestParam(required = false)
            UUID medicineId,

            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        UUID assignedFacilityId =
                accessService.requireAnalyticsViewer(userId);

        if (assignedFacilityId != null) {

            if (facilityId != null
                    && !facilityId.equals(assignedFacilityId)) {

                throw new AccessDeniedException(
                        "You are not authorized to access this facility's analytics"
                );
            }

            facilityId = assignedFacilityId;
        }

        return ResponseEntity.ok(
                analyticsService.getStockMovementTrends(
                        startDate,
                        endDate,
                        facilityId,
                        medicineId
                )
        );
    }

    // =========================================================
// STOCK-OUT RISK SUMMARY
// =========================================================

    @GetMapping("/stock-risk-summary")
    public MedicineStockRiskSummaryResponse getStockRiskSummary(

            @RequestParam(required = false)
            UUID facilityId,

            @RequestParam(required = false)
            UUID medicineId,

            Authentication authentication

    ) {

        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireAnalyticsViewer(userId);

        if (facilityScope != null) {

            if (facilityId != null
                    && !facilityScope.equals(facilityId)) {

                throw new AccessDeniedException(
                        "You are not authorized to access "
                                + "another facility's analytics."
                );
            }

            facilityId = facilityScope;
        }

        return analyticsService.getStockRiskSummary(
                facilityScope,
                facilityId,
                medicineId
        );
    }

    // =========================================================
// TRANSFER SUMMARY
// =========================================================

    @GetMapping("/transfer-summary")
    public MedicineTransferSummaryResponse getTransferSummary(

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @RequestParam(required = false)
            UUID facilityId,

            @RequestParam(required = false)
            UUID medicineId,

            Authentication authentication

    ) {

        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireAnalyticsViewer(userId);

        if (facilityScope != null) {

            if (facilityId != null
                    && !facilityScope.equals(facilityId)) {

                throw new AccessDeniedException(
                        "You are not authorized to access "
                                + "another facility's analytics."
                );
            }

            facilityId = facilityScope;
        }

        return analyticsService.getTransferSummary(
                startDate,
                endDate,
                facilityId,
                medicineId
        );
    }

    // =========================================================
    // AUTHENTICATED USER
    // =========================================================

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