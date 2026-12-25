
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.StockTransferRequest;
import com.orchestriq.backend.dto.StockTransferApprovalRequest;
import com.orchestriq.backend.dto.StockTransferDispatchRequest;
import com.orchestriq.backend.dto.StockTransferReceiptRequest;
import com.orchestriq.backend.dto.StockTransferResponse;

import com.orchestriq.backend.service.MedicineStockTransferService;
import com.orchestriq.backend.service.MedicineStockTransferReceiptService;
import com.orchestriq.backend.service.MedicineStockTransferQueryService;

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
@RequestMapping("/api/v1/stock-transfers")
public class MedicineStockTransferController {

    private final MedicineStockTransferService transferService;
    private final MedicineStockTransferReceiptService receiptService;
    private final MedicineStockTransferQueryService queryService;

    public MedicineStockTransferController(
            MedicineStockTransferService transferService,
            MedicineStockTransferReceiptService receiptService,
            MedicineStockTransferQueryService queryService) {

        this.transferService = transferService;
        this.receiptService = receiptService;
        this.queryService = queryService;
    }

    // ==========================================
    // 1. CREATE TRANSFER REQUEST
    // ==========================================

    @PostMapping
    public ResponseEntity<StockTransferResponse> createTransferRequest(
            @Valid @RequestBody StockTransferRequest request) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        StockTransferResponse response =
                transferService.createTransferRequest(
                        request,
                        authenticatedUserId
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // ==========================================
    // 2. APPROVE OR REJECT TRANSFER
    // ==========================================

    @PatchMapping("/{transferId}/decision")
    public ResponseEntity<StockTransferResponse> approveOrRejectTransfer(
            @PathVariable UUID transferId,
            @Valid @RequestBody StockTransferApprovalRequest request) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        StockTransferResponse response =
                transferService.approveOrRejectTransfer(
                        transferId,
                        request,
                        authenticatedUserId
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // 3. DISPATCH STOCK
    // ==========================================

    @PatchMapping("/{transferId}/dispatch")
    public ResponseEntity<StockTransferResponse> dispatchTransfer(
            @PathVariable UUID transferId,
            @Valid @RequestBody StockTransferDispatchRequest request) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        StockTransferResponse response =
                transferService.dispatchTransfer(
                        transferId,
                        request,
                        authenticatedUserId
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // 4. CONFIRM DESTINATION STOCK RECEIPT
    // ==========================================

    @PatchMapping("/{transferId}/receipt")
    public ResponseEntity<StockTransferResponse> receiveTransfer(
            @PathVariable UUID transferId,
            @Valid @RequestBody StockTransferReceiptRequest request) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        StockTransferResponse response =
                receiptService.receiveTransfer(
                        transferId,
                        request,
                        authenticatedUserId
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // 5. GET TRANSFER DETAILS
    // ==========================================

    @GetMapping("/{transferId}")
    public ResponseEntity<StockTransferResponse> getTransferDetails(
            @PathVariable UUID transferId) {

        UUID authenticatedUserId = getAuthenticatedUserId();

        StockTransferResponse response =
                queryService.getTransferDetails(
                        transferId,
                        authenticatedUserId
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // 6. GET TRANSFER HISTORY
    // ==========================================

    @GetMapping
    public ResponseEntity<List<StockTransferResponse>> getTransferHistory() {

        UUID authenticatedUserId = getAuthenticatedUserId();

        List<StockTransferResponse> response =
                queryService.getTransferHistory(
                        authenticatedUserId
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // AUTHENTICATED USER IDENTIFICATION
    // ==========================================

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
