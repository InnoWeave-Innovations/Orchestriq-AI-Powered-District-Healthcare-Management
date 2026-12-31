
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "doctor_specializations",
        schema = "public",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "doctor_specializations_unique",
                        columnNames = {"doctor_id", "specialization_id"}
                )
        }
)
public class DoctorSpecialization {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
            name = "doctor_specialization_id",
            nullable = false,
            updatable = false
    )
    private UUID doctorSpecializationId;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "specialization_id", nullable = false)
    private UUID specializationId;

    @Column(name = "assigned_by", nullable = false)
    private UUID assignedBy;

    @Column(name = "status", nullable = false, length = 10)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected DoctorSpecialization() {
        // Required by JPA
    }

    public static DoctorSpecialization create(
            UUID doctorId,
            UUID specializationId,
            UUID assignedBy
    ) {
        DoctorSpecialization mapping = new DoctorSpecialization();

        mapping.doctorId = doctorId;
        mapping.specializationId = specializationId;
        mapping.assignedBy = assignedBy;
        mapping.status = "ACTIVE";

        return mapping;
    }

    public void deactivate() {
        this.status = "INACTIVE";
    }

    public void reactivate(UUID assignedBy) {
        this.status = "ACTIVE";
        this.assignedBy = assignedBy;
    }

    @PrePersist
    protected void onCreate() {

        OffsetDateTime now = OffsetDateTime.now();

        if (doctorSpecializationId == null) {
            doctorSpecializationId = UUID.randomUUID();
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

    public UUID getDoctorSpecializationId() {
        return doctorSpecializationId;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public UUID getSpecializationId() {
        return specializationId;
    }

    public UUID getAssignedBy() {
        return assignedBy;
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
