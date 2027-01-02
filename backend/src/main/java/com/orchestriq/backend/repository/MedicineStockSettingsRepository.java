
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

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

    // Serialization point for stock mutations affecting one facility-medicine pair.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s FROM MedicineStockSettings s
            WHERE s.facilityId = :facilityId AND s.medicineId = :medicineId
            """)
    Optional<MedicineStockSettings> findForUpdate(
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );
}
