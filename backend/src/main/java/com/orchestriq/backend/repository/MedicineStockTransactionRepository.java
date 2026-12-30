
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockTransaction;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MedicineStockTransactionRepository
        extends JpaRepository<MedicineStockTransaction, UUID> {

    List<MedicineStockTransaction>
    findByInventoryIdOrderByTransactionDateDesc(UUID inventoryId);

    Page<MedicineStockTransaction>
    findByInventoryIdOrderByTransactionDateDesc(
            UUID inventoryId,
            Pageable pageable
    );

    List<MedicineStockTransaction>
    findByTransactionTypeOrderByTransactionDateDesc(String transactionType);

    List<MedicineStockTransaction>
    findByInventoryIdOrderByTransactionDateAscTransactionIdAsc(
            UUID inventoryId
    );

    List<MedicineStockTransaction>
    findByInventoryIdOrderByLedgerSequenceAsc(UUID inventoryId);

    boolean existsByReversesTransactionId(UUID reversesTransactionId);

    /**
     * Retrieves transactions inside the analysis period,
     * together with original transactions referenced by reversals
     * that occurred inside that period.
     *
     * This allows the analysis service to inspect the original
     * consumption transaction even when it predates the period.
     */
    @Query("""
            SELECT t
            FROM MedicineStockTransaction t
            WHERE t.inventoryId IN :inventoryIds
              AND (
                    (
                        t.transactionDate >= :startDate
                        AND t.transactionDate < :endDate
                    )
                    OR
                    t.transactionId IN (
                        SELECT r.reversesTransactionId
                        FROM MedicineStockTransaction r
                        WHERE r.inventoryId IN :inventoryIds
                          AND r.transactionDate >= :startDate
                          AND r.transactionDate < :endDate
                          AND r.reversesTransactionId IS NOT NULL
                    )
              )
            ORDER BY t.inventoryId ASC, t.ledgerSequence ASC
            """)
    List<MedicineStockTransaction> findTransactionsForAnalysis(
            @Param("inventoryIds") Collection<UUID> inventoryIds,
            @Param("startDate") OffsetDateTime startDate,
            @Param("endDate") OffsetDateTime endDate
    );
}
