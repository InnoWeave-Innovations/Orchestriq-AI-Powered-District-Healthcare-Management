
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "doctor_leaves", schema = "public")
public class DoctorLeave {

    public static final String FULL_DAY = "FULL_DAY";
    public static final String PARTIAL_DAY = "PARTIAL_DAY";

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String CANCELLED = "CANCELLED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "leave_id", nullable = false, updatable = false)
    private UUID leaveId;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "facility_id", nullable = false)
    private UUID facilityId;

    @Column(name = "leave_type", nullable = false, length = 20)
    private String leaveType;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "requested_by", nullable = false)
    private UUID requestedBy;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private OffsetDateTime reviewedAt;

    @Column(name = "review_remarks", columnDefinition = "TEXT")
    private String reviewRemarks;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected DoctorLeave() {
        // Required by JPA
    }

    public static DoctorLeave create(
            UUID doctorId,
            UUID facilityId,
            String leaveType,
            LocalDate startDate,
            LocalDate endDate,
            LocalTime startTime,
            LocalTime endTime,
            String reason,
            UUID requestedBy
    ) {
        DoctorLeave leave = new DoctorLeave();

        leave.doctorId = doctorId;
        leave.facilityId = facilityId;
        leave.leaveType = leaveType;
        leave.startDate = startDate;
        leave.endDate = endDate;
        leave.startTime = startTime;
        leave.endTime = endTime;
        leave.reason = reason;
        leave.requestedBy = requestedBy;
        leave.status = PENDING;

        return leave;
    }

    public void approve(UUID reviewerId, String remarks) {
        this.status = APPROVED;
        this.reviewedBy = reviewerId;
        this.reviewedAt = OffsetDateTime.now();
        this.reviewRemarks = remarks;
    }

    public void reject(UUID reviewerId, String remarks) {
        this.status = REJECTED;
        this.reviewedBy = reviewerId;
        this.reviewedAt = OffsetDateTime.now();
        this.reviewRemarks = remarks;
    }

    public void cancel() {
        this.status = CANCELLED;
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();

        if (leaveId == null) {
            leaveId = UUID.randomUUID();
        }

        if (status == null) {
            status = PENDING;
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

    public UUID getLeaveId() {
        return leaveId;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public UUID getFacilityId() {
        return facilityId;
    }

    public String getLeaveType() {
        return leaveType;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public String getReason() {
        return reason;
    }

    public String getStatus() {
        return status;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public UUID getReviewedBy() {
        return reviewedBy;
    }

    public OffsetDateTime getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewRemarks() {
        return reviewRemarks;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
