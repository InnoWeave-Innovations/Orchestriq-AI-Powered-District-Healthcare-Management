
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.DoctorAvailabilityResponse;
import com.orchestriq.backend.service.DoctorAvailabilityService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctor-availability")
public class DoctorAvailabilityController {

    private final DoctorAvailabilityService availabilityService;

    public DoctorAvailabilityController(
            DoctorAvailabilityService availabilityService
    ) {
        this.availabilityService = availabilityService;
    }

    @GetMapping
    @PreAuthorize(
            "hasAnyRole('DISTRICT_ADMIN', 'HOSPITAL_ADMIN', "
                    + "'HOSPITAL_STAFF', 'DOCTOR')"
    )
    public DoctorAvailabilityResponse getAvailability(

            @RequestParam UUID doctorId,

            @RequestParam UUID facilityId,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate

    ) {

        if (date != null) {

            if (startDate != null || endDate != null) {
                throw new IllegalArgumentException(
                        "Provide either date or startDate/endDate, not both"
                );
            }

            return availabilityService.getAvailability(
                    doctorId,
                    facilityId,
                    date,
                    date
            );
        }

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Provide date or both startDate and endDate"
            );
        }

        return availabilityService.getAvailability(
                doctorId,
                facilityId,
                startDate,
                endDate
        );
    }
}
