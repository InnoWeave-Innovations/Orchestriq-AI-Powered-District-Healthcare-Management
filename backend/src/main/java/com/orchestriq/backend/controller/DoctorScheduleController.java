
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.DoctorScheduleRequest;
import com.orchestriq.backend.dto.DoctorScheduleResponse;
import com.orchestriq.backend.service.DoctorScheduleService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctor-schedules")
public class DoctorScheduleController {

    private final DoctorScheduleService scheduleService;

    public DoctorScheduleController(
            DoctorScheduleService scheduleService
    ) {
        this.scheduleService = scheduleService;
    }

    // --------------------------------------------------
    // 1. CREATE SCHEDULE
    // --------------------------------------------------

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')"
    )
    public DoctorScheduleResponse createSchedule(
            @Valid @RequestBody DoctorScheduleRequest request
    ) {
        return scheduleService.createSchedule(request);
    }

    // --------------------------------------------------
    // 2. GET SCHEDULES BY DOCTOR
    // --------------------------------------------------

    @GetMapping("/doctor/{doctorId}")
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', "
                    + "'HOSPITAL_STAFF', 'DOCTOR')"
    )
    public List<DoctorScheduleResponse> getDoctorSchedules(
            @PathVariable UUID doctorId
    ) {
        return scheduleService.getDoctorSchedules(doctorId);
    }

    // --------------------------------------------------
    // 3. GET SCHEDULES BY FACILITY
    // --------------------------------------------------

    @GetMapping("/facility/{facilityId}")
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', "
                    + "'HOSPITAL_STAFF')"
    )
    public List<DoctorScheduleResponse> getFacilitySchedules(
            @PathVariable UUID facilityId
    ) {
        return scheduleService.getFacilitySchedules(facilityId);
    }

    // --------------------------------------------------
    // 4. GET SCHEDULE BY ID
    // --------------------------------------------------

    @GetMapping("/{scheduleId}")
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', "
                    + "'HOSPITAL_STAFF', 'DOCTOR')"
    )
    public DoctorScheduleResponse getScheduleById(
            @PathVariable UUID scheduleId
    ) {
        return scheduleService.getScheduleById(scheduleId);
    }

    // --------------------------------------------------
    // 5. DEACTIVATE SCHEDULE
    // --------------------------------------------------

    @PatchMapping("/{scheduleId}/deactivate")
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')"
    )
    public DoctorScheduleResponse deactivateSchedule(
            @PathVariable UUID scheduleId
    ) {
        return scheduleService.deactivateSchedule(scheduleId);
    }

    // --------------------------------------------------
    // 6. REACTIVATE SCHEDULE
    // --------------------------------------------------

    @PatchMapping("/{scheduleId}/reactivate")
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN')"
    )
    public DoctorScheduleResponse reactivateSchedule(
            @PathVariable UUID scheduleId
    ) {
        return scheduleService.reactivateSchedule(scheduleId);
    }
}
