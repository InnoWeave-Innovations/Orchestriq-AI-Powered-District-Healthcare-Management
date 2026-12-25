
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.Ward;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WardRepository extends JpaRepository<Ward, UUID> {

    // Check duplicate ward name within a facility
    boolean existsByFacility_FacilityIdAndWardNameIgnoreCase(
            UUID facilityId,
            String wardName
    );

    // Retrieve all wards belonging to a facility
    List<Ward> findAllByFacility_FacilityId(UUID facilityId);

    // Retrieve wards by facility and status
    List<Ward> findAllByFacility_FacilityIdAndStatus(
            UUID facilityId,
            String status
    );

    // Search wards by name within a facility
    List<Ward> findAllByFacility_FacilityIdAndWardNameContainingIgnoreCase(
            UUID facilityId,
            String wardName
    );

    // Find a specific ward within a facility
    Optional<Ward> findByWardIdAndFacility_FacilityId(
            UUID wardId,
            UUID facilityId
    );

    // Retrieve all wards across facilities (District Admin)
    List<Ward> findAllBy();

    // Retrieve wards across facilities by status
    List<Ward> findAllByStatus(String status);

    // Search wards across facilities
    List<Ward> findAllByWardNameContainingIgnoreCase(String wardName);


    boolean existsByFacility_FacilityIdAndWardNameIgnoreCaseAndWardIdNot(
            UUID facilityId,
            String wardName,
            UUID wardId
    );


}
