
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "bed_occupancy_records",
        schema = "public"
)
public class BedOccupancyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
            name = "occupancy_id",
            nullable = false,
            updatable = false
    )
    private UUID occupancyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bed_id", nullable = false)
    private Bed bed;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "occupied_from", nullable = false)
    private OffsetDateTime occupiedFrom;

    @Column(name = "released_at")
    private OffsetDateTime releasedAt;

    @Column(name = "recorded_by", nullable = false)
    private UUID recordedBy;

    @Column(name = "released_by")
    private UUID releasedBy;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected BedOccupancyRecord() {
    }

    public static BedOccupancyRecord create(
            Bed bed,
            UUID recordedBy
    ) {

        BedOccupancyRecord record = new BedOccupancyRecord();

        record.bed = bed;
        record.status = "ACTIVE";
        record.occupiedFrom = OffsetDateTime.now();
        record.recordedBy = recordedBy;

        return record;
    }

    public void release(UUID releasedBy) {

        if (!"ACTIVE".equals(status)) {
            throw new IllegalStateException(
                    "Only active occupancy records can be released"
            );
        }

        this.status = "RELEASED";
        this.releasedAt = OffsetDateTime.now();
        this.releasedBy = releasedBy;
    }

    @PrePersist
    protected void onCreate() {

        OffsetDateTime now = OffsetDateTime.now();

        if (status == null) {
            status = "ACTIVE";
        }

        if (occupiedFrom == null) {
            occupiedFrom = now;
        }

        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getOccupancyId() {
        return occupancyId;
    }

    public Bed getBed() {
        return bed;
    }

    public String getStatus() {
        return status;
    }

    public OffsetDateTime getOccupiedFrom() {
        return occupiedFrom;
    }

    public OffsetDateTime getReleasedAt() {
        return releasedAt;
    }

    public UUID getRecordedBy() {
        return recordedBy;
    }

    public UUID getReleasedBy() {
        return releasedBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
