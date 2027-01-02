package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockShortageOccurrence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicineStockShortageOccurrenceRepository
        extends JpaRepository<MedicineStockShortageOccurrence, UUID> {

    Optional<MedicineStockShortageOccurrence>
    findFirstByFacilityIdAndMedicineIdAndStatus(
            UUID facilityId, UUID medicineId, String status);

    List<MedicineStockShortageOccurrence> findByStatusOrderByFirstDetectedAtDesc(
            String status);

    List<MedicineStockShortageOccurrence>
    findByFacilityIdAndStatusOrderByFirstDetectedAtDesc(
            UUID facilityId, String status);

    List<MedicineStockShortageOccurrence>
    findByFacilityIdOrderByFirstDetectedAtDesc(UUID facilityId);

    List<MedicineStockShortageOccurrence> findAllByOrderByFirstDetectedAtDesc();
}
