
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.CreateWardRequest;
import com.orchestriq.backend.dto.UpdateWardRequest;
import com.orchestriq.backend.dto.WardResponse;

import com.orchestriq.backend.service.WardService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wards")
public class WardController {

    private final WardService wardService;

    public WardController(WardService wardService) {
        this.wardService = wardService;
    }

    // CREATE WARD

    @PostMapping
    public ResponseEntity<WardResponse> createWard(
            @Valid @RequestBody CreateWardRequest request,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        WardResponse response =
                wardService.createWard(request, userId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // GET ALL WARDS

    @GetMapping
    public ResponseEntity<List<WardResponse>> getAllWards(
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                wardService.getAllWards(userId)
        );
    }

    // GET WARD BY ID

    @GetMapping("/{wardId}")
    public ResponseEntity<WardResponse> getWardById(
            @PathVariable UUID wardId,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                wardService.getWardById(wardId, userId)
        );
    }

    // UPDATE WARD

    @PutMapping("/{wardId}")
    public ResponseEntity<WardResponse> updateWard(
            @PathVariable UUID wardId,
            @Valid @RequestBody UpdateWardRequest request,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                wardService.updateWard(wardId, request, userId)
        );
    }

    // UPDATE WARD STATUS

    @PatchMapping("/{wardId}/status")
    public ResponseEntity<WardResponse> updateWardStatus(
            @PathVariable UUID wardId,
            @RequestBody Map<String, String> request,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                wardService.updateWardStatus(
                        wardId,
                        request.get("status"),
                        userId
                )
        );
    }

    // SEARCH WARDS

    @GetMapping("/search")
    public ResponseEntity<List<WardResponse>> searchWards(
            @RequestParam String wardName,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                wardService.searchWards(wardName, userId)
        );
    }

    // FILTER WARDS BY STATUS

    @GetMapping("/filter")
    public ResponseEntity<List<WardResponse>> filterWardsByStatus(
            @RequestParam String status,
            Authentication authentication
    ) {

        UUID userId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                wardService.filterWardsByStatus(status, userId)
        );
    }
}
