
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "beds")
public class Bed {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "bed_id", nullable = false, updatable = false)
    private UUID bedId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ward_id", nullable = false)
    private Ward ward;

    @Column(name = "bed_number", nullable = false, length = 30)
    private String bedNumber;

    @Column(name = "bed_type", nullable = false, length = 30)
    private String bedType;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Bed() {
    }

    public static Bed create(
            Ward ward,
            String bedNumber,
            String bedType,
            String description,
            UUID createdBy) {

        Bed bed = new Bed();

        bed.ward = ward;
        bed.bedNumber = bedNumber;
        bed.bedType = bedType;
        bed.description = description;
        bed.status = "AVAILABLE";
        bed.createdBy = createdBy;

        return bed;
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();

        if (status == null) {
            status = "AVAILABLE";
        }

        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public void updateDetails(
            String bedNumber,
            String bedType,
            String description) {

        this.bedNumber = bedNumber;
        this.bedType = bedType;
        this.description = description;
    }

    public void changeStatus(String status) {
        this.status = status;
    }

    public UUID getBedId() {
        return bedId;
    }

    public Ward getWard() {
        return ward;
    }

    public String getBedNumber() {
        return bedNumber;
    }

    public String getBedType() {
        return bedType;
    }

    public String getDescription() {
        return description;
    }

    public String getStatus() {
        return status;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
