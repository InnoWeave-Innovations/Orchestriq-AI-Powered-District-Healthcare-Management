
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.BedOccupancyResponse;
import com.orchestriq.backend.entity.BedOccupancyRecord;
import com.orchestriq.backend.service.BedOccupancyService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/beds")
public class BedOccupancyController {

    private final BedOccupancyService bedOccupancyService;

    public BedOccupancyController(
            BedOccupancyService bedOccupancyService
    ) {
        this.bedOccupancyService = bedOccupancyService;
    }

    // RECORD BED OCCUPANCY

    @PostMapping("/{bedId}/occupancy")
    public ResponseEntity<BedOccupancyResponse> recordOccupancy(
            @PathVariable UUID bedId,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        BedOccupancyRecord record =
                bedOccupancyService.recordOccupancy(bedId, userId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(BedOccupancyResponse.from(record));
    }

    // RELEASE BED OCCUPANCY

    @PatchMapping("/{bedId}/occupancy/release")
    public ResponseEntity<BedOccupancyResponse> releaseOccupancy(
            @PathVariable UUID bedId,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        BedOccupancyRecord record =
                bedOccupancyService.releaseOccupancy(bedId, userId);

        return ResponseEntity.ok(
                BedOccupancyResponse.from(record)
        );
    }
}
