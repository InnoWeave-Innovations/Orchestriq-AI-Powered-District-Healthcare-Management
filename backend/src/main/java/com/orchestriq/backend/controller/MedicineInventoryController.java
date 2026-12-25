
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.ReceiveStockRequest;
import com.orchestriq.backend.dto.ReceiveStockResponse;
import com.orchestriq.backend.dto.IssueStockRequest;
import com.orchestriq.backend.dto.IssueStockResponse;

import com.orchestriq.backend.service.MedicineInventoryService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/medicine-inventory")
public class MedicineInventoryController {

    private final MedicineInventoryService inventoryService;

    public MedicineInventoryController(
            MedicineInventoryService inventoryService
    ) {
        this.inventoryService = inventoryService;
    }

    // =========================================================
    // RECEIVE MEDICINE STOCK
    // =========================================================

    @PostMapping("/receive")
    public ResponseEntity<ReceiveStockResponse> receiveStock(
            @Valid @RequestBody ReceiveStockRequest request
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        ReceiveStockResponse response =
                inventoryService.receiveStock(request, authenticatedUserId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // =========================================================
    // ISSUE MEDICINE STOCK - FEFO
    // =========================================================

    @PostMapping("/issue")
    public ResponseEntity<List<IssueStockResponse>> issueStock(
            @Valid @RequestBody IssueStockRequest request
    ) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        List<IssueStockResponse> response =
                inventoryService.issueStock(request, authenticatedUserId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // =========================================================
    // AUTHENTICATED USER IDENTIFICATION
    // =========================================================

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
