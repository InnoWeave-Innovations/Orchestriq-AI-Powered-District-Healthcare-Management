
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockTransfer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicineStockTransferRepository
        extends JpaRepository<MedicineStockTransfer, UUID> {

    Optional<MedicineStockTransfer> findByTransferNumber(
            String transferNumber
    );

    List<MedicineStockTransfer> findBySourceFacilityId(
            UUID sourceFacilityId
    );

    List<MedicineStockTransfer> findByDestinationFacilityId(
            UUID destinationFacilityId
    );

    List<MedicineStockTransfer> findByStatus(
            String status
    );

    List<MedicineStockTransfer> findBySourceFacilityIdAndStatus(
            UUID sourceFacilityId,
            String status
    );

    List<MedicineStockTransfer> findByDestinationFacilityIdAndStatus(
            UUID destinationFacilityId,
            String status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t
        FROM MedicineStockTransfer t
        WHERE t.transferId = :transferId
    """)
    Optional<MedicineStockTransfer> findByTransferIdForUpdate(
            @Param("transferId") UUID transferId
    );
}
