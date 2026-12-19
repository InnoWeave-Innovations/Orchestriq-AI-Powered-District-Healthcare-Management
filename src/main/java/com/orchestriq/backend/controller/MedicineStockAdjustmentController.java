
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.StockAdjustmentRequest;
import com.orchestriq.backend.dto.StockAdjustmentResponse;
import com.orchestriq.backend.service.MedicineStockAdjustmentService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/medicine-inventory")
public class MedicineStockAdjustmentController {

    private final MedicineStockAdjustmentService adjustmentService;

    public MedicineStockAdjustmentController(
            MedicineStockAdjustmentService adjustmentService
    ) {
        this.adjustmentService = adjustmentService;
    }

    // Adjust medicine stock quantity
    @PostMapping("/adjust")
    public ResponseEntity<StockAdjustmentResponse> adjustStock(
            @Valid @RequestBody StockAdjustmentRequest request,
            Authentication authentication
    ) {

        // Get authenticated user ID from JWT principal
        UUID authenticatedUserId =
                UUID.fromString(authentication.getName());

        StockAdjustmentResponse response =
                adjustmentService.adjustStock(
                        request,
                        authenticatedUserId
                );

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(response);
    }
}
