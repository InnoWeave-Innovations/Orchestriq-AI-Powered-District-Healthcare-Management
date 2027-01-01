
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.DoctorLeaveRequest;
import com.orchestriq.backend.dto.DoctorLeaveResponse;
import com.orchestriq.backend.dto.DoctorLeaveReviewRequest;
import com.orchestriq.backend.service.DoctorLeaveService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctor-leaves")
public class DoctorLeaveController {

    private final DoctorLeaveService leaveService;

    public DoctorLeaveController(
            DoctorLeaveService leaveService
    ) {
        this.leaveService = leaveService;
    }

    // --------------------------------------------------
    // 1. SUBMIT LEAVE REQUEST
    // --------------------------------------------------

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(
            "hasAnyRole('DOCTOR', 'HOSPITAL_ADMIN', 'DISTRICT_ADMIN')"
    )
    public DoctorLeaveResponse submitLeaveRequest(
            @Valid @RequestBody DoctorLeaveRequest request
    ) {
        return leaveService.submitLeaveRequest(request);
    }

    // --------------------------------------------------
    // 2. REVIEW LEAVE REQUEST
    // --------------------------------------------------

    @PatchMapping("/{leaveId}/review")
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')"
    )
    public DoctorLeaveResponse reviewLeaveRequest(
            @PathVariable UUID leaveId,
            @Valid @RequestBody DoctorLeaveReviewRequest request
    ) {
        return leaveService.reviewLeaveRequest(
                leaveId,
                request
        );
    }

    // --------------------------------------------------
    // 3. CANCEL LEAVE REQUEST
    // --------------------------------------------------

    @PatchMapping("/{leaveId}/cancel")
    @PreAuthorize(
            "hasAnyRole('DOCTOR', 'HOSPITAL_ADMIN', 'DISTRICT_ADMIN')"
    )
    public DoctorLeaveResponse cancelLeaveRequest(
            @PathVariable UUID leaveId
    ) {
        return leaveService.cancelLeaveRequest(leaveId);
    }

    // --------------------------------------------------
    // 4. GET LEAVE REQUESTS BY DOCTOR
    // --------------------------------------------------

    @GetMapping("/doctor/{doctorId}")
    @PreAuthorize(
            "hasAnyRole('DOCTOR', 'HOSPITAL_ADMIN', 'DISTRICT_ADMIN')"
    )
    public List<DoctorLeaveResponse> getDoctorLeaves(
            @PathVariable UUID doctorId
    ) {
        return leaveService.getDoctorLeaves(doctorId);
    }

    // --------------------------------------------------
    // 5. GET LEAVE REQUESTS BY FACILITY
    // --------------------------------------------------

    @GetMapping("/facility/{facilityId}")
    @PreAuthorize(
            "hasAnyRole('HOSPITAL_ADMIN', 'DISTRICT_ADMIN')"
    )
    public List<DoctorLeaveResponse> getFacilityLeaves(
            @PathVariable UUID facilityId
    ) {
        return leaveService.getFacilityLeaves(facilityId);
    }

    // --------------------------------------------------
    // 6. GET LEAVE REQUEST BY ID
    // --------------------------------------------------

    @GetMapping("/{leaveId}")
    @PreAuthorize(
            "hasAnyRole('DOCTOR', 'HOSPITAL_ADMIN', 'DISTRICT_ADMIN')"
    )
    public DoctorLeaveResponse getLeaveById(
            @PathVariable UUID leaveId
    ) {
        return leaveService.getLeaveById(leaveId);
    }
}
