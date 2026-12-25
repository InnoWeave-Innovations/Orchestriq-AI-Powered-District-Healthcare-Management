
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "wards", schema = "public")
public class Ward {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "ward_id", nullable = false, updatable = false)
    private UUID wardId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "facility_id", nullable = false)
    private HealthcareFacility facility;

    @Column(name = "ward_name", nullable = false, length = 100)
    private String wardName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "floor_name", length = 50)
    private String floorName;

    @Column(name = "status", nullable = false, length = 10)
    private String status;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Ward() {
    }

    public static Ward create(
            HealthcareFacility facility,
            String wardName,
            String description,
            String floorName,
            UUID createdBy
    ) {
        Ward ward = new Ward();

        ward.facility = facility;
        ward.wardName = wardName;
        ward.description = description;
        ward.floorName = floorName;
        ward.status = "ACTIVE";
        ward.createdBy = createdBy;

        return ward;
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();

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

    public void updateDetails(
            String wardName,
            String description,
            String floorName
    ) {
        this.wardName = wardName;
        this.description = description;
        this.floorName = floorName;
    }

    public void changeStatus(String status) {
        this.status = status;
    }

    public UUID getWardId() {
        return wardId;
    }

    public HealthcareFacility getFacility() {
        return facility;
    }

    public String getWardName() {
        return wardName;
    }

    public String getDescription() {
        return description;
    }

    public String getFloorName() {
        return floorName;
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
