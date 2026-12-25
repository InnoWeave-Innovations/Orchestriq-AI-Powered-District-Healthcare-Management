
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.Doctor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record DoctorResponse(

        UUID doctorId,
        UUID userId,
        String fullName,
        String email,

        UUID designationId,
        String designationName,

        String doctorCode,
        String medicalRegistrationNumber,
        String registrationAuthority,
        String gender,
        LocalDate dateOfBirth,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt

) {

    public static DoctorResponse from(
            Doctor doctor,
            String fullName,
            String email,
            UUID designationId,
            String designationName) {

        return new DoctorResponse(
                doctor.getDoctorId(),
                doctor.getUserId(),
                fullName,
                email,
                designationId,
                designationName,
                doctor.getDoctorCode(),
                doctor.getMedicalRegistrationNumber(),
                doctor.getRegistrationAuthority(),
                doctor.getGender(),
                doctor.getDateOfBirth(),
                doctor.getStatus(),
                doctor.getCreatedAt(),
                doctor.getUpdatedAt()
        );
    }
}
