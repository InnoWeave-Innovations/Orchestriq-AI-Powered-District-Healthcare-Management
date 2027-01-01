
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.Ward;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface WardAnalyticsRepository
        extends JpaRepository<Ward, UUID> {

    interface FacilityWardAnalyticsProjection {

        UUID getFacilityId();

        String getFacilityName();

        Long getTotalWards();

        Long getActiveWards();

        Long getInactiveWards();
    }

    @Query(value = """
            SELECT
                f.facility_id AS "facilityId",
                f.facility_name AS "facilityName",

                COUNT(w.ward_id) AS "totalWards",

                COUNT(w.ward_id)
                    FILTER (WHERE w.status = 'ACTIVE')
                    AS "activeWards",

                COUNT(w.ward_id)
                    FILTER (WHERE w.status = 'INACTIVE')
                    AS "inactiveWards"

            FROM public.healthcare_facilities f

            LEFT JOIN public.wards w
                ON w.facility_id = f.facility_id

            WHERE f.status = 'ACTIVE'

              AND (
                    CAST(:facilityId AS uuid) IS NULL
                    OR f.facility_id = CAST(:facilityId AS uuid)
              )

            GROUP BY
                f.facility_id,
                f.facility_name

            ORDER BY
                f.facility_name
            """, nativeQuery = true)
    List<FacilityWardAnalyticsProjection> findFacilityWardAnalytics(
            @Param("facilityId") UUID facilityId
    );
}
