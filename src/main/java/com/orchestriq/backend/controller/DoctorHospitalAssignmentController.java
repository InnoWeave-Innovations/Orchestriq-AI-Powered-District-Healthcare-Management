
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.AssignDoctorRequest;
import com.orchestriq.backend.dto.DoctorHospitalAssignmentResponse;
import com.orchestriq.backend.service.DoctorHospitalAssignmentService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctor-assignments")
public class DoctorHospitalAssignmentController {

    private final DoctorHospitalAssignmentService assignmentService;

    public DoctorHospitalAssignmentController(
            DoctorHospitalAssignmentService assignmentService
    ) {
        this.assignmentService = assignmentService;
    }

    // --------------------------------------------------
    // 1. ASSIGN DOCTOR TO HEALTHCARE FACILITY
    // --------------------------------------------------

    @PostMapping
    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    public ResponseEntity<DoctorHospitalAssignmentResponse> assignDoctor(
            @Valid @RequestBody AssignDoctorRequest request
    ) {

        DoctorHospitalAssignmentResponse response =
                assignmentService.assignDoctor(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // --------------------------------------------------
    // 2. GET DOCTOR ASSIGNMENTS
    // --------------------------------------------------

    @GetMapping("/doctor/{doctorId}")
    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    public ResponseEntity<List<DoctorHospitalAssignmentResponse>>
    getDoctorAssignments(
            @PathVariable UUID doctorId
    ) {

        List<DoctorHospitalAssignmentResponse> response =
                assignmentService.getDoctorAssignments(doctorId);

        return ResponseEntity.ok(response);
    }

    // --------------------------------------------------
    // 3. GET FACILITY DOCTOR ASSIGNMENTS
    // --------------------------------------------------

    @GetMapping("/facility/{facilityId}")
    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    public ResponseEntity<List<DoctorHospitalAssignmentResponse>>
    getFacilityAssignments(
            @PathVariable UUID facilityId
    ) {

        List<DoctorHospitalAssignmentResponse> response =
                assignmentService.getFacilityAssignments(facilityId);

        return ResponseEntity.ok(response);
    }

    // --------------------------------------------------
    // 4. DEACTIVATE DOCTOR ASSIGNMENT
    // --------------------------------------------------

    @PatchMapping("/{assignmentId}/deactivate")
    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    public ResponseEntity<DoctorHospitalAssignmentResponse>
    deactivateAssignment(
            @PathVariable UUID assignmentId
    ) {

        DoctorHospitalAssignmentResponse response =
                assignmentService.deactivateAssignment(assignmentId);

        return ResponseEntity.ok(response);
    }

    // --------------------------------------------------
    // 5. REACTIVATE DOCTOR ASSIGNMENT
    // --------------------------------------------------

    @PatchMapping("/{assignmentId}/reactivate")
    @PreAuthorize("hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')")
    public ResponseEntity<DoctorHospitalAssignmentResponse>
    reactivateAssignment(
            @PathVariable UUID assignmentId
    ) {

        DoctorHospitalAssignmentResponse response =
                assignmentService.reactivateAssignment(assignmentId);

        return ResponseEntity.ok(response);
    }
}
