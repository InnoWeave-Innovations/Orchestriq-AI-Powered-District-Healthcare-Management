
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.DoctorLeave;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorLeaveRepository
        extends JpaRepository<DoctorLeave, UUID> {

    List<DoctorLeave> findAllByDoctorIdOrderByStartDateAsc(
            UUID doctorId
    );

    List<DoctorLeave> findAllByFacilityIdOrderByStartDateAsc(
            UUID facilityId
    );

    List<DoctorLeave> findAllByDoctorIdAndStatusOrderByStartDateAsc(
            UUID doctorId,
            String status
    );

    List<DoctorLeave> findAllByFacilityIdAndStatusOrderByStartDateAsc(
            UUID facilityId,
            String status
    );

    Optional<DoctorLeave> findByLeaveIdAndDoctorId(
            UUID leaveId,
            UUID doctorId
    );

    List<DoctorLeave> findAllByStatusOrderByCreatedAtDesc(
            String status
    );

    /**
     * Checks whether an approved full-day leave overlaps
     * the requested date range.
     */
    @Query("""
            SELECT COUNT(l) > 0
            FROM DoctorLeave l
            WHERE l.doctorId = :doctorId
              AND l.facilityId = :facilityId
              AND l.status = 'APPROVED'
              AND l.leaveType = 'FULL_DAY'
              AND l.startDate <= :endDate
              AND l.endDate >= :startDate
            """)
    boolean existsApprovedFullDayOverlap(
            @Param("doctorId") UUID doctorId,
            @Param("facilityId") UUID facilityId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    /**
     * Checks whether an approved partial-day leave overlaps
     * a requested time interval on the same date.
     */
    @Query("""
            SELECT COUNT(l) > 0
            FROM DoctorLeave l
            WHERE l.doctorId = :doctorId
              AND l.facilityId = :facilityId
              AND l.status = 'APPROVED'
              AND l.leaveType = 'PARTIAL_DAY'
              AND l.startDate = :leaveDate
              AND l.startTime < :endTime
              AND l.endTime > :startTime
            """)
    boolean existsApprovedPartialDayOverlap(
            @Param("doctorId") UUID doctorId,
            @Param("facilityId") UUID facilityId,
            @Param("leaveDate") LocalDate leaveDate,
            @Param("startTime") java.time.LocalTime startTime,
            @Param("endTime") java.time.LocalTime endTime
    );

    /**
     * Finds approved leave records overlapping a date range.
     * Useful when checking schedule availability.
     */
    @Query("""
            SELECT l
            FROM DoctorLeave l
            WHERE l.doctorId = :doctorId
              AND l.facilityId = :facilityId
              AND l.status = 'APPROVED'
              AND l.startDate <= :endDate
              AND l.endDate >= :startDate
            ORDER BY l.startDate ASC, l.startTime ASC
            """)
    List<DoctorLeave> findApprovedLeavesOverlappingDateRange(
            @Param("doctorId") UUID doctorId,
            @Param("facilityId") UUID facilityId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
