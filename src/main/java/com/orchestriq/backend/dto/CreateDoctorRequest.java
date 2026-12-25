
package com.orchestriq.backend.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.UUID;

public record CreateDoctorRequest(

        @NotBlank(message = "Full name is required")
        @Size(max = 150)
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Size(max = 255)
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100)
        String password,

        @NotNull(message = "Designation is required")
        UUID designationId,

        @NotBlank(message = "Doctor code is required")
        @Size(max = 30)
        String doctorCode,

        @NotBlank(message = "Medical registration number is required")
        @Size(max = 100)
        String medicalRegistrationNumber,

        @NotBlank(message = "Registration authority is required")
        @Size(max = 150)
        String registrationAuthority,

        @NotBlank(message = "Gender is required")
        String gender,

        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth

) {}
