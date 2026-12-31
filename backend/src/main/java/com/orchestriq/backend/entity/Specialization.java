
package com.orchestriq.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "specializations", schema = "public")
public class Specialization {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
            name = "specialization_id",
            nullable = false,
            updatable = false
    )
    private UUID specializationId;

    @Column(
            name = "specialization_name",
            nullable = false,
            length = 100
    )
    private String specializationName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "status", nullable = false, length = 10)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Specialization() {
        // Required by JPA
    }

    public static Specialization create(
            String specializationName,
            String description
    ) {

        Specialization specialization = new Specialization();

        specialization.specializationName = specializationName;
        specialization.description = description;
        specialization.status = "ACTIVE";

        return specialization;
    }

    public void updateDetails(
            String specializationName,
            String description
    ) {

        this.specializationName = specializationName;
        this.description = description;
    }

    public void changeStatus(String status) {
        this.status = status;
    }

    @PrePersist
    protected void onCreate() {

        OffsetDateTime now = OffsetDateTime.now();

        if (specializationId == null) {
            specializationId = UUID.randomUUID();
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

    public UUID getSpecializationId() {
        return specializationId;
    }

    public String getSpecializationName() {
        return specializationName;
    }

    public String getDescription() {
        return description;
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
