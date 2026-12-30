
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineInventoryDailyHistory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MedicineInventoryDailyHistoryRepository
        extends JpaRepository<MedicineInventoryDailyHistory, UUID> {

    Optional<MedicineInventoryDailyHistory>
    findByInventoryIdAndHistoryDate(
            UUID inventoryId,
            LocalDate historyDate
    );

    List<MedicineInventoryDailyHistory>
    findByInventoryIdOrderByHistoryDateAsc(
            UUID inventoryId
    );

    List<MedicineInventoryDailyHistory>
    findByInventoryIdAndHistoryDateBetweenOrderByHistoryDateAsc(
            UUID inventoryId,
            LocalDate startDate,
            LocalDate endDate
    );

    @Modifying(flushAutomatically = true)
    @Query("""
            DELETE FROM MedicineInventoryDailyHistory h
            WHERE h.inventoryId = :inventoryId
              AND h.historyDate >= :fromDate
            """)
    int deleteByInventoryIdAndHistoryDateGreaterThanEqual(
            UUID inventoryId,
            LocalDate fromDate
    );

    List<MedicineInventoryDailyHistory>
    findByInventoryIdInAndHistoryDateBetweenOrderByInventoryIdAscHistoryDateAsc(
            Collection<UUID> inventoryIds,
            LocalDate startDate,
            LocalDate endDate
    );
}
