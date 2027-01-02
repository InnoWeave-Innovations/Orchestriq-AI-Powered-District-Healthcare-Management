
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineInventory;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;

public interface MedicineInventoryRepository
        extends JpaRepository<MedicineInventory, UUID> {

    List<MedicineInventory> findByFacilityId(UUID facilityId);

    List<MedicineInventory> findByMedicineId(UUID medicineId);

    List<MedicineInventory> findByFacilityIdAndMedicineId(
            UUID facilityId,
            UUID medicineId
    );

    Optional<MedicineInventory> findByFacilityIdAndMedicineIdAndBatchNumber(
            UUID facilityId,
            UUID medicineId,
            String batchNumber
    );

    List<MedicineInventory> findByFacilityIdAndAvailableQuantityGreaterThan(
            UUID facilityId,
            Integer quantity
    );

    List<MedicineInventory>
    findByFacilityIdAndMedicineIdAndAvailableQuantityGreaterThan(
            UUID facilityId,
            UUID medicineId,
            Integer quantity
    );

    // =========================================================
    // LOCK EXISTING BATCH
    // =========================================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT i
        FROM MedicineInventory i
        WHERE i.facilityId = :facilityId
          AND i.medicineId = :medicineId
          AND i.batchNumber = :batchNumber
    """)
    Optional<MedicineInventory> findBatchForUpdate(
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId,
            @Param("batchNumber") String batchNumber
    );

    // =========================================================
    // AVAILABLE BATCHES - FEFO
    // Includes batches expiring on the current date.
    // Pessimistic locking is preserved.
    // =========================================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT i
        FROM MedicineInventory i
        WHERE i.facilityId = :facilityId
          AND i.medicineId = :medicineId
          AND i.expiryDate >= :currentDate
          AND i.availableQuantity > 0
        ORDER BY i.expiryDate ASC, i.manufacturingDate ASC
    """)
    List<MedicineInventory> findAvailableBatchesForUpdate(
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId,
            @Param("currentDate") LocalDate currentDate
    );

    // =========================================================
    // LOCK INVENTORY BY ID
    // =========================================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT i
        FROM MedicineInventory i
        WHERE i.inventoryId = :inventoryId
    """)
    Optional<MedicineInventory> findByIdForUpdate(
            @Param("inventoryId") UUID inventoryId
    );

    List<MedicineInventory> findByFacilityIdIn(Collection<UUID> facilityIds);

    // Targeted real-time usable-stock aggregate; TEST and expired batches are excluded.
    @Query("""
            SELECT COALESCE(SUM(i.availableQuantity), 0)
            FROM MedicineInventory i
            WHERE i.facilityId = :facilityId
              AND i.medicineId = :medicineId
              AND i.inventoryClassification = :classification
              AND i.expiryDate >= :currentDate
            """)
    Long sumUsableOperationalStock(
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId,
            @Param("classification") String classification,
            @Param("currentDate") LocalDate currentDate
    );
}
