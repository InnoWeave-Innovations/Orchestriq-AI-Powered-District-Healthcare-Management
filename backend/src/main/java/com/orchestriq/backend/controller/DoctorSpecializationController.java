
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.DoctorSpecializationRequest;
import com.orchestriq.backend.dto.DoctorSpecializationResponse;
import com.orchestriq.backend.service.DoctorSpecializationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctor-specializations")
public class DoctorSpecializationController {

    private final DoctorSpecializationService doctorSpecializationService;

    public DoctorSpecializationController(
            DoctorSpecializationService doctorSpecializationService
    ) {
        this.doctorSpecializationService = doctorSpecializationService;
    }

    // --------------------------------------------------
    // 1. ASSIGN SPECIALIZATION TO DOCTOR
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DoctorSpecializationResponse assignSpecialization(
            @Valid @RequestBody DoctorSpecializationRequest request
    ) {
        return doctorSpecializationService.assignSpecialization(request);
    }

    // --------------------------------------------------
    // 2. GET DOCTOR SPECIALIZATION MAPPINGS
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', 'HOSPITAL_STAFF', 'DOCTOR')")
    @GetMapping("/doctor/{doctorId}")
    public List<DoctorSpecializationResponse> getDoctorMappings(
            @PathVariable UUID doctorId
    ) {
        return doctorSpecializationService.getDoctorMappings(doctorId);
    }

    // --------------------------------------------------
    // 3. GET SPECIALIZATION MAPPINGS
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', 'HOSPITAL_STAFF', 'DOCTOR')")
    @GetMapping("/specialization/{specializationId}")
    public List<DoctorSpecializationResponse> getSpecializationMappings(
            @PathVariable UUID specializationId
    ) {
        return doctorSpecializationService.getSpecializationMappings(
                specializationId
        );
    }

    // --------------------------------------------------
    // 4. GET MAPPING BY ID
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', 'HOSPITAL_STAFF', 'DOCTOR')")
    @GetMapping("/{mappingId}")
    public DoctorSpecializationResponse getMappingById(
            @PathVariable UUID mappingId
    ) {
        return doctorSpecializationService.getMappingById(mappingId);
    }

    // --------------------------------------------------
    // 5. DEACTIVATE MAPPING
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    @PatchMapping("/{mappingId}/deactivate")
    public DoctorSpecializationResponse deactivateMapping(
            @PathVariable UUID mappingId
    ) {
        return doctorSpecializationService.deactivateMapping(mappingId);
    }

    // --------------------------------------------------
    // 6. REACTIVATE MAPPING
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    @PatchMapping("/{mappingId}/reactivate")
    public DoctorSpecializationResponse reactivateMapping(
            @PathVariable UUID mappingId
    ) {
        return doctorSpecializationService.reactivateMapping(mappingId);
    }
}
