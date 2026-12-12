
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicineStockSettingsRepository
        extends JpaRepository<MedicineStockSettings, UUID> {

    Optional<MedicineStockSettings> findByFacilityIdAndMedicineId(
            UUID facilityId,
            UUID medicineId
    );

    List<MedicineStockSettings> findByFacilityId(UUID facilityId);

    List<MedicineStockSettings> findByMedicineId(UUID medicineId);
}
