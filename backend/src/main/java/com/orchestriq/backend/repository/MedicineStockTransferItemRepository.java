
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockTransferItem;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicineStockTransferItemRepository
        extends JpaRepository<MedicineStockTransferItem, UUID> {

    List<MedicineStockTransferItem> findByTransferId(
            UUID transferId
    );

    Optional<MedicineStockTransferItem> findByTransferIdAndMedicineId(
            UUID transferId,
            UUID medicineId
    );

    List<MedicineStockTransferItem> findByMedicineId(
            UUID medicineId
    );

    boolean existsByTransferIdAndMedicineId(
            UUID transferId,
            UUID medicineId
    );
}
