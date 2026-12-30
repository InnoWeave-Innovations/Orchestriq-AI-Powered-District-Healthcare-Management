package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.HealthcareFacility;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface HealthcareFacilityRepository
        extends JpaRepository<HealthcareFacility, UUID> {

    boolean existsByFacilityNameIgnoreCase(String facilityName);

    List<HealthcareFacility> findByStatus(String status);

    boolean existsByFacilityIdAndStatus(UUID facilityId, String status);
}