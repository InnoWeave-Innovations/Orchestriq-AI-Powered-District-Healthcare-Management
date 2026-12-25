
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.BedOccupancyRecord;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import java.util.Collection;

public interface BedOccupancyRecordRepository
        extends JpaRepository<BedOccupancyRecord, UUID> {

    // Find the active occupancy record for a bed
    Optional<BedOccupancyRecord>
    findByBed_BedIdAndStatus(
            UUID bedId,
            String status
    );

    // Check whether a bed already has an active occupancy
    boolean existsByBed_BedIdAndStatus(
            UUID bedId,
            String status
    );

    // Retrieve occupancy history for a bed
    List<BedOccupancyRecord>
    findAllByBed_BedIdOrderByOccupiedFromDesc(
            UUID bedId
    );

    // Retrieve all active occupancy records for a facility
    List<BedOccupancyRecord>
    findAllByBed_Ward_Facility_FacilityIdAndStatus(
            UUID facilityId,
            String status
    );

    // Retrieve all active occupancy records for a ward
    List<BedOccupancyRecord>
    findAllByBed_Ward_WardIdAndStatus(
            UUID wardId,
            String status
    );

    @Query("""
       SELECT r.bed.bedId
       FROM BedOccupancyRecord r
       WHERE r.status = 'ACTIVE'
       AND r.bed.bedId IN :bedIds
       """)
    List<UUID> findActiveBedIds(
            @Param("bedIds") Collection<UUID> bedIds
    );
}
