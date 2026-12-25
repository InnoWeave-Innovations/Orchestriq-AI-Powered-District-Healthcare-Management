
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockTransferBatch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicineStockTransferBatchRepository
        extends JpaRepository<MedicineStockTransferBatch, UUID> {

    List<MedicineStockTransferBatch> findByTransferItemId(
            UUID transferItemId
    );

    Optional<MedicineStockTransferBatch> findByTransferItemIdAndSourceInventoryId(
            UUID transferItemId,
            UUID sourceInventoryId
    );

    List<MedicineStockTransferBatch> findBySourceInventoryId(
            UUID sourceInventoryId
    );

    List<MedicineStockTransferBatch> findByDestinationInventoryId(
            UUID destinationInventoryId
    );

    boolean existsByTransferItemIdAndSourceInventoryId(
            UUID transferItemId,
            UUID sourceInventoryId
    );
}
