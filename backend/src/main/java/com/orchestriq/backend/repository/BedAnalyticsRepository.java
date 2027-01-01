
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.Bed;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BedAnalyticsRepository
        extends JpaRepository<Bed, UUID> {

    interface FacilityBedAnalyticsProjection {

        UUID getFacilityId();

        String getFacilityName();

        String getBedType();

        Long getTotalBeds();

        Long getOccupiedBeds();

        Long getAvailableBeds();

        Long getMaintenanceBeds();

        Long getBlockedBeds();

        Long getOccupancyStatusMismatches();
    }

    @Query(value = """
            SELECT

                f.facility_id AS "facilityId",

                f.facility_name AS "facilityName",

                b.bed_type AS "bedType",

                COUNT(DISTINCT b.bed_id) AS "totalBeds",

                COUNT(DISTINCT b.bed_id)
                    FILTER (
                        WHERE occupancy.bed_id IS NOT NULL
                    ) AS "occupiedBeds",

                COUNT(DISTINCT b.bed_id)
                    FILTER (
                        WHERE b.status = 'AVAILABLE'
                          AND occupancy.bed_id IS NULL
                    ) AS "availableBeds",

                COUNT(DISTINCT b.bed_id)
                    FILTER (
                        WHERE b.status = 'MAINTENANCE'
                    ) AS "maintenanceBeds",

                COUNT(DISTINCT b.bed_id)
                    FILTER (
                        WHERE b.status = 'BLOCKED'
                    ) AS "blockedBeds",

                COUNT(DISTINCT b.bed_id)
                    FILTER (
                        WHERE
                            (
                                b.status = 'AVAILABLE'
                                AND occupancy.bed_id IS NOT NULL
                            )
                            OR
                            (
                                b.status = 'OCCUPIED'
                                AND occupancy.bed_id IS NULL
                            )
                            OR
                            (
                                b.status IN ('MAINTENANCE', 'BLOCKED')
                                AND occupancy.bed_id IS NOT NULL
                            )
                    ) AS "occupancyStatusMismatches"

            FROM public.beds b

            INNER JOIN public.wards w
                ON w.ward_id = b.ward_id

            INNER JOIN public.healthcare_facilities f
                ON f.facility_id = w.facility_id

            LEFT JOIN (
                SELECT DISTINCT bed_id
                FROM public.bed_occupancy_records
                WHERE status = 'ACTIVE'
            ) occupancy
                ON occupancy.bed_id = b.bed_id

            WHERE f.status = 'ACTIVE'
              AND w.status = 'ACTIVE'

              AND (
                    CAST(:facilityId AS uuid) IS NULL
                    OR f.facility_id = CAST(:facilityId AS uuid)
              )

            GROUP BY
                f.facility_id,
                f.facility_name,
                b.bed_type

            ORDER BY
                f.facility_name,
                b.bed_type

            """, nativeQuery = true)
    List<FacilityBedAnalyticsProjection> findFacilityBedAnalytics(
            @Param("facilityId") UUID facilityId
    );
}
