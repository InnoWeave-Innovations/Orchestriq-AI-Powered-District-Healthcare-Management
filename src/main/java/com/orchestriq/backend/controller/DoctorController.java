
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.CreateDoctorRequest;
import com.orchestriq.backend.dto.DoctorResponse;
import com.orchestriq.backend.service.DoctorService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/doctors")
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    // --------------------------------------------------
    // 1. REGISTER DOCTOR
    // --------------------------------------------------

    @PostMapping
    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    public ResponseEntity<DoctorResponse> registerDoctor(
            @Valid @RequestBody CreateDoctorRequest request) {

        DoctorResponse response =
                doctorService.registerDoctor(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // --------------------------------------------------
    // 2. GET ALL DOCTORS
    // --------------------------------------------------

    @GetMapping
    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    public ResponseEntity<List<DoctorResponse>> getAllDoctors() {

        List<DoctorResponse> doctors =
                doctorService.getAllDoctors();

        return ResponseEntity.ok(doctors);
    }

}
