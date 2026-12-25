
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "doctors",
        schema = "public",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "doctors_registration_unique",
                        columnNames = {
                                "registration_authority",
                                "medical_registration_number"
                        }
                )
        }
)
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "doctor_id", nullable = false, updatable = false)
    private UUID doctorId;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "doctor_code", nullable = false, unique = true, length = 30)
    private String doctorCode;

    @Column(name = "medical_registration_number", nullable = false, length = 100)
    private String medicalRegistrationNumber;

    @Column(name = "registration_authority", nullable = false, length = 150)
    private String registrationAuthority;

    @Column(name = "gender", nullable = false, length = 20)
    private String gender;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "status", nullable = false, length = 10)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Doctor() {
        // Required by JPA
    }

    public static Doctor create(
            UUID userId,
            String doctorCode,
            String medicalRegistrationNumber,
            String registrationAuthority,
            String gender,
            LocalDate dateOfBirth) {

        Doctor doctor = new Doctor();

        doctor.userId = userId;
        doctor.doctorCode = doctorCode;
        doctor.medicalRegistrationNumber = medicalRegistrationNumber;
        doctor.registrationAuthority = registrationAuthority;
        doctor.gender = gender;
        doctor.dateOfBirth = dateOfBirth;
        doctor.status = "ACTIVE";

        return doctor;
    }

    @PrePersist
    protected void onCreate() {

        OffsetDateTime now = OffsetDateTime.now();

        if (doctorId == null) {
            doctorId = UUID.randomUUID();
        }

        if (status == null) {
            status = "ACTIVE";
        }

        if (createdAt == null) {
            createdAt = now;
        }

        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public void changeStatus(String status) {
        this.status = status;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getDoctorCode() {
        return doctorCode;
    }

    public String getMedicalRegistrationNumber() {
        return medicalRegistrationNumber;
    }

    public String getRegistrationAuthority() {
        return registrationAuthority;
    }

    public String getGender() {
        return gender;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
