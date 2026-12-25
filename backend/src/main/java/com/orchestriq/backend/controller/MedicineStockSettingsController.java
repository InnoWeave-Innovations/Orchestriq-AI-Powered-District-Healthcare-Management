
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.MedicineStockSettingsRequest;
import com.orchestriq.backend.dto.MedicineStockSettingsResponse;
import com.orchestriq.backend.service.MedicineStockSettingsService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/medicine-stock-settings")
public class MedicineStockSettingsController {

    private final MedicineStockSettingsService settingsService;

    public MedicineStockSettingsController(
            MedicineStockSettingsService settingsService
    ) {
        this.settingsService = settingsService;
    }

    @PostMapping
    public ResponseEntity<MedicineStockSettingsResponse> saveSettings(
            @Valid @RequestBody MedicineStockSettingsRequest request
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        MedicineStockSettingsResponse response =
                settingsService.saveSettings(request, authenticatedUserId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping
    public ResponseEntity<MedicineStockSettingsResponse> getSettings(
            @RequestParam UUID facilityId,
            @RequestParam UUID medicineId
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        MedicineStockSettingsResponse response =
                settingsService.getSettings(
                        facilityId,
                        medicineId,
                        authenticatedUserId
                );

        return ResponseEntity.ok(response);
    }

    private UUID getAuthenticatedUserId() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            throw new AccessDeniedException(
                    "Authentication is required"
            );
        }

        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException exception) {
            throw new AccessDeniedException(
                    "Invalid authenticated user"
            );
        }
    }
}
