
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
