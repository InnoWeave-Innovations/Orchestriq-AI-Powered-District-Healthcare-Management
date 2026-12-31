
package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineStockTransfer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicineStockTransferRepository
        extends JpaRepository<MedicineStockTransfer, UUID> {

    interface TransferSummaryProjection {

        Long getTotalTransferRequests();

        Long getPendingTransfers();

        Long getApprovedTransfers();

        Long getRejectedTransfers();

        Long getDispatchedTransfers();

        Long getPartiallyReceivedTransfers();

        Long getCompletedTransfers();

        Long getTotalDispatchedQuantity();

        Long getTotalReceivedQuantity();
    }

    interface DonorActivityProjection {

        UUID getFacilityId();

        String getFacilityName();

        Long getDispatchedTransferCount();

        Long getDispatchedQuantity();
    }

    interface RecipientActivityProjection {

        UUID getFacilityId();

        String getFacilityName();

        Long getReceivedTransferCount();

        Long getReceivedQuantity();
    }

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

    @Query(value = """
    SELECT

        (
            SELECT COUNT(*)
            FROM medicine_stock_transfers t
            WHERE t.requested_at >= :startDate
              AND t.requested_at < :endDate

              AND (
                  :facilityId IS NULL
                  OR t.source_facility_id = :facilityId
                  OR t.destination_facility_id = :facilityId
              )

              AND (
                  :medicineId IS NULL
                  OR EXISTS (
                      SELECT 1
                      FROM medicine_stock_transfer_items ti
                      WHERE ti.transfer_id = t.transfer_id
                        AND ti.medicine_id = :medicineId
                  )
              )
        ) AS "totalTransferRequests",

        (
            SELECT COUNT(*)
            FROM medicine_stock_transfers t
            WHERE t.requested_at >= :startDate
              AND t.requested_at < :endDate
              AND t.status = 'REQUESTED'

              AND (
                  :facilityId IS NULL
                  OR t.source_facility_id = :facilityId
                  OR t.destination_facility_id = :facilityId
              )

              AND (
                  :medicineId IS NULL
                  OR EXISTS (
                      SELECT 1
                      FROM medicine_stock_transfer_items ti
                      WHERE ti.transfer_id = t.transfer_id
                        AND ti.medicine_id = :medicineId
                  )
              )
        ) AS "pendingTransfers",

        (
            SELECT COUNT(*)
            FROM medicine_stock_transfers t
            WHERE t.requested_at >= :startDate
              AND t.requested_at < :endDate
              AND t.status = 'APPROVED'

              AND (
                  :facilityId IS NULL
                  OR t.source_facility_id = :facilityId
                  OR t.destination_facility_id = :facilityId
              )

              AND (
                  :medicineId IS NULL
                  OR EXISTS (
                      SELECT 1
                      FROM medicine_stock_transfer_items ti
                      WHERE ti.transfer_id = t.transfer_id
                        AND ti.medicine_id = :medicineId
                  )
              )
        ) AS "approvedTransfers",

        (
            SELECT COUNT(*)
            FROM medicine_stock_transfers t
            WHERE t.requested_at >= :startDate
              AND t.requested_at < :endDate
              AND t.status = 'REJECTED'

              AND (
                  :facilityId IS NULL
                  OR t.source_facility_id = :facilityId
                  OR t.destination_facility_id = :facilityId
              )

              AND (
                  :medicineId IS NULL
                  OR EXISTS (
                      SELECT 1
                      FROM medicine_stock_transfer_items ti
                      WHERE ti.transfer_id = t.transfer_id
                        AND ti.medicine_id = :medicineId
                  )
              )
        ) AS "rejectedTransfers",

        (
            SELECT COUNT(*)
            FROM medicine_stock_transfers t
            WHERE t.dispatched_at >= :startDate
              AND t.dispatched_at < :endDate

              AND (
                  :facilityId IS NULL
                  OR t.source_facility_id = :facilityId
                  OR t.destination_facility_id = :facilityId
              )

              AND (
                  :medicineId IS NULL
                  OR EXISTS (
                      SELECT 1
                      FROM medicine_stock_transfer_items ti
                      WHERE ti.transfer_id = t.transfer_id
                        AND ti.medicine_id = :medicineId
                  )
              )
        ) AS "dispatchedTransfers",

        (
            SELECT COUNT(*)
            FROM medicine_stock_transfers t
            WHERE t.received_at >= :startDate
              AND t.received_at < :endDate
              AND t.status = 'PARTIALLY_RECEIVED'

              AND (
                  :facilityId IS NULL
                  OR t.source_facility_id = :facilityId
                  OR t.destination_facility_id = :facilityId
              )

              AND (
                  :medicineId IS NULL
                  OR EXISTS (
                      SELECT 1
                      FROM medicine_stock_transfer_items ti
                      WHERE ti.transfer_id = t.transfer_id
                        AND ti.medicine_id = :medicineId
                  )
              )
        ) AS "partiallyReceivedTransfers",

        (
            SELECT COUNT(*)
            FROM medicine_stock_transfers t
            WHERE t.received_at >= :startDate
              AND t.received_at < :endDate
              AND t.status = 'RECEIVED'

              AND (
                  :facilityId IS NULL
                  OR t.source_facility_id = :facilityId
                  OR t.destination_facility_id = :facilityId
              )

              AND (
                  :medicineId IS NULL
                  OR EXISTS (
                      SELECT 1
                      FROM medicine_stock_transfer_items ti
                      WHERE ti.transfer_id = t.transfer_id
                        AND ti.medicine_id = :medicineId
                  )
              )
        ) AS "completedTransfers",

        COALESCE((
            SELECT SUM(b.dispatched_quantity)

            FROM medicine_stock_transfers t

            INNER JOIN medicine_stock_transfer_items ti
                ON ti.transfer_id = t.transfer_id

            INNER JOIN medicine_stock_transfer_batches b
                ON b.transfer_item_id = ti.transfer_item_id

            INNER JOIN medicine_inventory i
                ON i.inventory_id = b.source_inventory_id

            WHERE t.dispatched_at >= :startDate
              AND t.dispatched_at < :endDate

              AND i.inventory_classification = 'OPERATIONAL'

              AND (:facilityId IS NULL
                   OR t.source_facility_id = :facilityId
                   OR t.destination_facility_id = :facilityId)

              AND (:medicineId IS NULL
                   OR ti.medicine_id = :medicineId)

        ), 0) AS "totalDispatchedQuantity",

        COALESCE((
            SELECT SUM(b.received_quantity)

            FROM medicine_stock_transfers t

            INNER JOIN medicine_stock_transfer_items ti
                ON ti.transfer_id = t.transfer_id

            INNER JOIN medicine_stock_transfer_batches b
                ON b.transfer_item_id = ti.transfer_item_id

            INNER JOIN medicine_inventory i
                ON i.inventory_id = b.source_inventory_id

            WHERE t.received_at >= :startDate
              AND t.received_at < :endDate

              AND i.inventory_classification = 'OPERATIONAL'

              AND (:facilityId IS NULL
                   OR t.source_facility_id = :facilityId
                   OR t.destination_facility_id = :facilityId)

              AND (:medicineId IS NULL
                   OR ti.medicine_id = :medicineId)

        ), 0) AS "totalReceivedQuantity"

    """, nativeQuery = true)
    TransferSummaryProjection getTransferSummary(
            @Param("startDate") OffsetDateTime startDate,
            @Param("endDate") OffsetDateTime endDate,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    @Query(value = """
    SELECT
        t.source_facility_id AS "facilityId",

        f.facility_name AS "facilityName",

        COUNT(DISTINCT t.transfer_id)
            AS "dispatchedTransferCount",

        COALESCE(
            SUM(b.dispatched_quantity), 0
        ) AS "dispatchedQuantity"

    FROM medicine_stock_transfers t

    INNER JOIN healthcare_facilities f
        ON f.facility_id = t.source_facility_id

    INNER JOIN medicine_stock_transfer_items ti
        ON ti.transfer_id = t.transfer_id

    INNER JOIN medicine_stock_transfer_batches b
        ON b.transfer_item_id = ti.transfer_item_id

    INNER JOIN medicine_inventory i
        ON i.inventory_id = b.source_inventory_id

    WHERE t.dispatched_at >= :startDate
      AND t.dispatched_at < :endDate

      AND i.inventory_classification = 'OPERATIONAL'

      AND (:facilityId IS NULL
           OR t.source_facility_id = :facilityId
           OR t.destination_facility_id = :facilityId)

      AND (:medicineId IS NULL
           OR ti.medicine_id = :medicineId)

    GROUP BY t.source_facility_id, f.facility_name

    ORDER BY f.facility_name ASC

    """, nativeQuery = true)
    List<DonorActivityProjection> getDonorActivity(
            @Param("startDate") OffsetDateTime startDate,
            @Param("endDate") OffsetDateTime endDate,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    @Query(value = """
    SELECT
        t.destination_facility_id AS "facilityId",

        f.facility_name AS "facilityName",

        COUNT(DISTINCT t.transfer_id)
            AS "receivedTransferCount",

        COALESCE(
            SUM(b.received_quantity), 0
        ) AS "receivedQuantity"

    FROM medicine_stock_transfers t

    INNER JOIN healthcare_facilities f
        ON f.facility_id = t.destination_facility_id

    INNER JOIN medicine_stock_transfer_items ti
        ON ti.transfer_id = t.transfer_id

    INNER JOIN medicine_stock_transfer_batches b
        ON b.transfer_item_id = ti.transfer_item_id

    INNER JOIN medicine_inventory i
        ON i.inventory_id = b.source_inventory_id

    WHERE t.received_at >= :startDate
      AND t.received_at < :endDate

      AND i.inventory_classification = 'OPERATIONAL'

      AND (:facilityId IS NULL
           OR t.source_facility_id = :facilityId
           OR t.destination_facility_id = :facilityId)

      AND (:medicineId IS NULL
           OR ti.medicine_id = :medicineId)

    GROUP BY t.destination_facility_id, f.facility_name

    ORDER BY f.facility_name ASC

    """, nativeQuery = true)
    List<RecipientActivityProjection> getRecipientActivity(
            @Param("startDate") OffsetDateTime startDate,
            @Param("endDate") OffsetDateTime endDate,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );


}
