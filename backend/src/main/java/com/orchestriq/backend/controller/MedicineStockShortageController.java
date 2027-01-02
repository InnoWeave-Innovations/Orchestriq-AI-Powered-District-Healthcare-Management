package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.MedicineStockShortageResponse;
import com.orchestriq.backend.service.MedicineStockShortageQueryService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/medicine-shortages")
public class MedicineStockShortageController {

    private final MedicineStockShortageQueryService queryService;

    public MedicineStockShortageController(MedicineStockShortageQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/active")
    public List<MedicineStockShortageResponse> getActive(Authentication authentication) {
        return queryService.getActive(authenticatedUserId(authentication));
    }

    @GetMapping("/facility/{facilityId}")
    public List<MedicineStockShortageResponse> getFacility(
            @PathVariable UUID facilityId, Authentication authentication) {
        return queryService.getFacility(facilityId, authenticatedUserId(authentication));
    }

    @GetMapping("/history")
    public List<MedicineStockShortageResponse> getHistory(
            @RequestParam(required = false) UUID facilityId,
            Authentication authentication) {
        return queryService.getHistory(facilityId, authenticatedUserId(authentication));
    }

    @GetMapping("/{occurrenceId}")
    public MedicineStockShortageResponse getOne(
            @PathVariable UUID occurrenceId, Authentication authentication) {
        return queryService.getOne(occurrenceId, authenticatedUserId(authentication));
    }

    private UUID authenticatedUserId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException exception) {
            throw new AccessDeniedException("Invalid authenticated user");
        }
    }
}
