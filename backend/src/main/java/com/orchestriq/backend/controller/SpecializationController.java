
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.SpecializationRequest;
import com.orchestriq.backend.dto.SpecializationResponse;
import com.orchestriq.backend.dto.SpecializationStatusRequest;
import com.orchestriq.backend.service.SpecializationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/specializations")
public class SpecializationController {

    private final SpecializationService specializationService;

    public SpecializationController(
            SpecializationService specializationService
    ) {
        this.specializationService = specializationService;
    }

    // --------------------------------------------------
    // 1. CREATE SPECIALIZATION
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SpecializationResponse createSpecialization(
            @Valid @RequestBody SpecializationRequest request
    ) {

        return specializationService.createSpecialization(request);
    }

    // --------------------------------------------------
    // 2. GET ALL SPECIALIZATIONS
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', 'HOSPITAL_STAFF', 'DOCTOR')")
    @GetMapping
    public List<SpecializationResponse> getAllSpecializations() {

        return specializationService.getAllSpecializations();
    }

    // --------------------------------------------------
    // 3. GET SPECIALIZATION BY ID
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', 'HOSPITAL_STAFF', 'DOCTOR')")
    @GetMapping("/{id}")
    public SpecializationResponse getSpecializationById(
            @PathVariable UUID id
    ) {

        return specializationService.getSpecializationById(id);
    }

    // --------------------------------------------------
    // 4. SEARCH SPECIALIZATIONS
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', 'HOSPITAL_STAFF', 'DOCTOR')")
    @GetMapping("/search")
    public List<SpecializationResponse> searchSpecializations(
            @RequestParam String keyword
    ) {

        return specializationService.searchSpecializations(keyword);
    }

    // --------------------------------------------------
    // 5. FILTER SPECIALIZATIONS BY STATUS
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', 'HOSPITAL_STAFF', 'DOCTOR')")
    @GetMapping("/status/{status}")
    public List<SpecializationResponse> getSpecializationsByStatus(
            @PathVariable String status
    ) {

        return specializationService.getSpecializationsByStatus(status);
    }

    // --------------------------------------------------
    // 6. UPDATE SPECIALIZATION
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    @PutMapping("/{id}")
    public SpecializationResponse updateSpecialization(
            @PathVariable UUID id,
            @Valid @RequestBody SpecializationRequest request
    ) {

        return specializationService.updateSpecialization(id, request);
    }

    // --------------------------------------------------
    // 7. CHANGE SPECIALIZATION STATUS
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    @PatchMapping("/{id}/status")
    public SpecializationResponse changeSpecializationStatus(
            @PathVariable UUID id,
            @Valid @RequestBody SpecializationStatusRequest request
    ) {

        return specializationService.changeSpecializationStatus(
                id,
                request.status()
        );
    }
}
