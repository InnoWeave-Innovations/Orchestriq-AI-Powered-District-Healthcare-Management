
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.BedResponse;
import com.orchestriq.backend.dto.CreateBedRequest;
import com.orchestriq.backend.dto.UpdateBedRequest;
import com.orchestriq.backend.service.BedService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/beds")
public class BedController {

    private final BedService bedService;

    public BedController(BedService bedService) {
        this.bedService = bedService;
    }

    // 1. CREATE BED

    @PostMapping
    public ResponseEntity<BedResponse> createBed(
            @Valid @RequestBody CreateBedRequest request,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        BedResponse response =
                bedService.createBed(request, userId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // 2. GET ALL BEDS

    @GetMapping
    public ResponseEntity<List<BedResponse>> getAllBeds(
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                bedService.getAllBeds(userId)
        );
    }

    // 3. GET BED BY ID

    @GetMapping("/{bedId}")
    public ResponseEntity<BedResponse> getBedById(
            @PathVariable UUID bedId,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                bedService.getBedById(bedId, userId)
        );
    }

    // 4. UPDATE BED DETAILS

    @PutMapping("/{bedId}")
    public ResponseEntity<BedResponse> updateBed(
            @PathVariable UUID bedId,
            @Valid @RequestBody UpdateBedRequest request,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                bedService.updateBed(bedId, request, userId)
        );
    }

    // 5. UPDATE BED STATUS

    @PatchMapping("/{bedId}/status")
    public ResponseEntity<BedResponse> updateBedStatus(
            @PathVariable UUID bedId,
            @RequestParam String status,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                bedService.updateBedStatus(
                        bedId,
                        status,
                        userId
                )
        );
    }

    // 6. SEARCH BEDS

    @GetMapping("/search")
    public ResponseEntity<List<BedResponse>> searchBeds(
            @RequestParam String bedNumber,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                bedService.searchBeds(bedNumber, userId)
        );
    }

    // 7. FILTER BEDS BY STATUS

    @GetMapping("/filter/status")
    public ResponseEntity<List<BedResponse>> filterBedsByStatus(
            @RequestParam String status,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                bedService.filterBedsByStatus(status, userId)
        );
    }

    // 8. FILTER BEDS BY TYPE

    @GetMapping("/filter/type")
    public ResponseEntity<List<BedResponse>> filterBedsByType(
            @RequestParam String bedType,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                bedService.filterBedsByType(bedType, userId)
        );
    }
}
