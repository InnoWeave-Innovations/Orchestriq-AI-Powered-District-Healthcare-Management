
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "doctor_hospital_assignments",
        schema = "public",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "doctor_assignment_unique",
                        columnNames = {"doctor_id", "facility_id"}
                )
        }
)
public class DoctorHospitalAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "assignment_id", nullable = false, updatable = false)
    private UUID assignmentId;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "facility_id", nullable = false)
    private UUID facilityId;

    @Column(name = "assigned_by", nullable = false)
    private UUID assignedBy;

    @Column(name = "status", nullable = false, length = 10)
    private String status;

    @Column(name = "assigned_at", nullable = false)
    private OffsetDateTime assignedAt;

    @Column(name = "unassigned_at")
    private OffsetDateTime unassignedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected DoctorHospitalAssignment() {
    }

    public static DoctorHospitalAssignment create(
            UUID doctorId,
            UUID facilityId,
            UUID assignedBy
    ) {
        DoctorHospitalAssignment assignment =
                new DoctorHospitalAssignment();

        assignment.doctorId = doctorId;
        assignment.facilityId = facilityId;
        assignment.assignedBy = assignedBy;
        assignment.status = "ACTIVE";

        return assignment;
    }

    // Deactivate an existing doctor-hospital assignment
    public void deactivate() {
        this.status = "INACTIVE";
        this.unassignedAt = OffsetDateTime.now();
    }

    // Reactivate an existing doctor-hospital assignment
    public void reactivate(UUID assignedBy) {
        this.status = "ACTIVE";
        this.assignedBy = assignedBy;
        this.assignedAt = OffsetDateTime.now();
        this.unassignedAt = null;
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();

        if (assignmentId == null) {
            assignmentId = UUID.randomUUID();
        }

        if (status == null) {
            status = "ACTIVE";
        }

        if (assignedAt == null) {
            assignedAt = now;
        }

        if (createdAt == null) {
            createdAt = now;
        }

        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getAssignmentId() {
        return assignmentId;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public UUID getFacilityId() {
        return facilityId;
    }

    public UUID getAssignedBy() {
        return assignedBy;
    }

    public String getStatus() {
        return status;
    }

    public OffsetDateTime getAssignedAt() {
        return assignedAt;
    }

    public OffsetDateTime getUnassignedAt() {
        return unassignedAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
