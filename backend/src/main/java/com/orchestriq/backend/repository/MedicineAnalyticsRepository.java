package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.MedicineInventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface MedicineAnalyticsRepository
        extends JpaRepository<MedicineInventory, UUID> {

    interface StockTotalsProjection {

        Long getTotalUsableStock();

        Long getNearExpiryStock();

        Long getExpiredStock();

        Long getFacilityCount();

        Long getMedicineCount();
    }

    interface ExpiryBatchProjection {

        UUID getInventoryId();

        UUID getFacilityId();

        String getFacilityName();

        UUID getMedicineId();

        String getMedicineName();

        String getBatchNumber();

        LocalDate getExpiryDate();

        Integer getAvailableQuantity();
    }

    interface FacilityStockProjection {

        UUID getFacilityId();

        String getFacilityName();

        Long getTotalUsableStock();
    }

    interface MedicineStockProjection {

        UUID getMedicineId();

        String getMedicineName();

        Long getTotalUsableStock();
    }

    interface ConsumptionTrendProjection {
        LocalDate getPeriodStart();
        Long getQuantityConsumed();
    }

    interface StockMovementTrendProjection {

        LocalDate getPeriodStart();

        Long getReceiptInQuantity();

        Long getConsumptionOutQuantity();

        Long getTransferInQuantity();

        Long getTransferOutQuantity();

        Long getAdjustmentInQuantity();

        Long getAdjustmentOutQuantity();

        Long getExpiredWriteOffQuantity();

        Long getReversalInQuantity();

        Long getReversalOutQuantity();
    }

    interface StockRiskTotalsProjection {

        Long getTotalMedicinesAnalysed();

        Long getCriticalRiskCount();

        Long getHighRiskCount();

        Long getMediumRiskCount();

        Long getLowRiskCount();

        Long getUndeterminedRiskCount();

        Long getInsufficientDataCount();

        Long getZeroStockWarningCount();
    }

    interface FacilityRiskProjection {

        UUID getFacilityId();

        String getFacilityName();

        Long getCriticalRiskCount();

        Long getHighRiskCount();

        Long getMediumRiskCount();

        Long getLowRiskCount();

        Long getUndeterminedRiskCount();
    }

    interface MedicineRiskProjection {

        UUID getMedicineId();

        String getMedicineName();

        Long getCriticalRiskCount();

        Long getHighRiskCount();

        Long getMediumRiskCount();

        Long getLowRiskCount();

        Long getUndeterminedRiskCount();
    }

    // =========================================================
    // OVERALL STOCK TOTALS
    // =========================================================

    @Query("""
        SELECT
            COALESCE(
                SUM(
                    CASE
                        WHEN i.expiryDate >= :currentDate
                        THEN i.availableQuantity
                        ELSE 0
                    END
                ), 0
            ) AS totalUsableStock,

            COALESCE(
                SUM(
                    CASE
                        WHEN i.expiryDate >= :currentDate
                         AND i.expiryDate <= :nearExpiryDate
                        THEN i.availableQuantity
                        ELSE 0
                    END
                ), 0
            ) AS nearExpiryStock,

            COALESCE(
                SUM(
                    CASE
                        WHEN i.expiryDate < :currentDate
                        THEN i.availableQuantity
                        ELSE 0
                    END
                ), 0
            ) AS expiredStock,

            COUNT(DISTINCT i.facilityId) AS facilityCount,

            COUNT(DISTINCT i.medicineId) AS medicineCount

        FROM MedicineInventory i

        WHERE i.inventoryClassification = 'OPERATIONAL'

          AND (:facilityId IS NULL
               OR i.facilityId = :facilityId)

          AND (:medicineId IS NULL
               OR i.medicineId = :medicineId)
    """)
    StockTotalsProjection getStockTotals(
            @Param("currentDate") LocalDate currentDate,
            @Param("nearExpiryDate") LocalDate nearExpiryDate,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    // =========================================================
    // FACILITY-WISE STOCK DISTRIBUTION
    // =========================================================

    @Query("""
        SELECT
            i.facilityId AS facilityId,

            f.facilityName AS facilityName,

            COALESCE(
                SUM(
                    CASE
                        WHEN i.expiryDate >= :currentDate
                        THEN i.availableQuantity
                        ELSE 0
                    END
                ), 0
            ) AS totalUsableStock

        FROM MedicineInventory i,
             HealthcareFacility f

        WHERE f.facilityId = i.facilityId

          AND i.inventoryClassification = 'OPERATIONAL'

          AND (:facilityId IS NULL
               OR i.facilityId = :facilityId)

          AND (:medicineId IS NULL
               OR i.medicineId = :medicineId)

        GROUP BY i.facilityId, f.facilityName

        ORDER BY f.facilityName ASC
    """)
    List<FacilityStockProjection> getFacilityStockDistribution(
            @Param("currentDate") LocalDate currentDate,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    // =========================================================
    // MEDICINE-WISE STOCK DISTRIBUTION
    // =========================================================

    @Query("""
        SELECT
            i.medicineId AS medicineId,

            m.genericName AS medicineName,

            COALESCE(
                SUM(
                    CASE
                        WHEN i.expiryDate >= :currentDate
                        THEN i.availableQuantity
                        ELSE 0
                    END
                ), 0
            ) AS totalUsableStock

        FROM MedicineInventory i,
             Medicine m

        WHERE m.medicineId = i.medicineId

          AND i.inventoryClassification = 'OPERATIONAL'

          AND (:facilityId IS NULL
               OR i.facilityId = :facilityId)

          AND (:medicineId IS NULL
               OR i.medicineId = :medicineId)

        GROUP BY i.medicineId, m.genericName

        ORDER BY m.genericName ASC
    """)
    List<MedicineStockProjection> getMedicineStockDistribution(
            @Param("currentDate") LocalDate currentDate,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    // =========================================================
// NEAR-EXPIRY BATCHES
// =========================================================

    @Query(
            value = """
        SELECT
            i.inventoryId AS inventoryId,
            i.facilityId AS facilityId,
            f.facilityName AS facilityName,
            i.medicineId AS medicineId,
            m.genericName AS medicineName,
            i.batchNumber AS batchNumber,
            i.expiryDate AS expiryDate,
            i.availableQuantity AS availableQuantity

        FROM MedicineInventory i,
             HealthcareFacility f,
             Medicine m

        WHERE f.facilityId = i.facilityId
          AND m.medicineId = i.medicineId

          AND i.inventoryClassification = 'OPERATIONAL'
          AND i.availableQuantity > 0

          AND i.expiryDate >= :currentDate
          AND i.expiryDate <= :nearExpiryDate

          AND (:facilityId IS NULL
               OR i.facilityId = :facilityId)

          AND (:medicineId IS NULL
               OR i.medicineId = :medicineId)

        ORDER BY i.expiryDate ASC, i.inventoryId ASC
        """,

            countQuery = """
        SELECT COUNT(i)

        FROM MedicineInventory i

        WHERE i.inventoryClassification = 'OPERATIONAL'
          AND i.availableQuantity > 0

          AND i.expiryDate >= :currentDate
          AND i.expiryDate <= :nearExpiryDate

          AND (:facilityId IS NULL
               OR i.facilityId = :facilityId)

          AND (:medicineId IS NULL
               OR i.medicineId = :medicineId)
        """
    )
    Page<ExpiryBatchProjection> findNearExpiryBatches(
            @Param("currentDate") LocalDate currentDate,
            @Param("nearExpiryDate") LocalDate nearExpiryDate,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId,
            Pageable pageable
    );


// =========================================================
// EXPIRED BATCHES
// =========================================================

    @Query(
            value = """
        SELECT
            i.inventoryId AS inventoryId,
            i.facilityId AS facilityId,
            f.facilityName AS facilityName,
            i.medicineId AS medicineId,
            m.genericName AS medicineName,
            i.batchNumber AS batchNumber,
            i.expiryDate AS expiryDate,
            i.availableQuantity AS availableQuantity

        FROM MedicineInventory i,
             HealthcareFacility f,
             Medicine m

        WHERE f.facilityId = i.facilityId
          AND m.medicineId = i.medicineId

          AND i.inventoryClassification = 'OPERATIONAL'
          AND i.availableQuantity > 0

          AND i.expiryDate < :currentDate

          AND (:facilityId IS NULL
               OR i.facilityId = :facilityId)

          AND (:medicineId IS NULL
               OR i.medicineId = :medicineId)

        ORDER BY i.expiryDate ASC, i.inventoryId ASC
        """,

            countQuery = """
        SELECT COUNT(i)

        FROM MedicineInventory i

        WHERE i.inventoryClassification = 'OPERATIONAL'
          AND i.availableQuantity > 0

          AND i.expiryDate < :currentDate

          AND (:facilityId IS NULL
               OR i.facilityId = :facilityId)

          AND (:medicineId IS NULL
               OR i.medicineId = :medicineId)
        """
    )
    Page<ExpiryBatchProjection> findExpiredBatches(
            @Param("currentDate") LocalDate currentDate,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId,
            Pageable pageable
    );

    // =========================================================
// CONSUMPTION TRENDS — NET OF VALID REVERSALS
// =========================================================

    @Query(value = """
    SELECT
        CAST(
            DATE_TRUNC(
                CAST(:aggregation AS text),
                t.transaction_date AT TIME ZONE 'Asia/Kolkata'
            ) AS date
        ) AS "periodStart",

        COALESCE(SUM(t.quantity), 0) AS "quantityConsumed"

    FROM medicine_stock_transactions t

    INNER JOIN medicine_inventory i
        ON i.inventory_id = t.inventory_id

    WHERE i.inventory_classification = 'OPERATIONAL'

      AND t.movement_origin = 'CONSUMPTION'
      AND t.transaction_purpose = 'CONSUMPTION'
      AND t.transaction_type = 'STOCK_OUT'

      AND t.transaction_date >= :startDate
      AND t.transaction_date < :endDate

      AND (:facilityId IS NULL
           OR i.facility_id = :facilityId)

      AND (:medicineId IS NULL
           OR i.medicine_id = :medicineId)

      AND NOT EXISTS (
          SELECT 1
          FROM medicine_stock_transactions r

          WHERE r.inventory_id = t.inventory_id
            AND r.reverses_transaction_id = t.transaction_id
            AND r.movement_origin = 'REVERSAL'
            AND r.transaction_purpose = t.transaction_purpose
            AND r.quantity = t.quantity
            AND r.transaction_type = 'STOCK_IN'
      )

    GROUP BY 1

    ORDER BY 1 ASC
    """, nativeQuery = true)
    List<ConsumptionTrendProjection> findConsumptionTrends(
            @Param("startDate") OffsetDateTime startDate,
            @Param("endDate") OffsetDateTime endDate,
            @Param("aggregation") String aggregation,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    @Query(value = """
    SELECT
        CAST(
            DATE_TRUNC(
                CAST(:aggregation AS text),
                t.transaction_date AT TIME ZONE 'Asia/Kolkata'
            ) AS date
        ) AS "periodStart",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'RECEIPT'
                 AND t.transaction_purpose = 'RECEIPT'
                 AND t.transaction_type = 'STOCK_IN'
                THEN t.quantity ELSE 0
            END
        ), 0) AS "receiptInQuantity",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'CONSUMPTION'
                 AND t.transaction_purpose = 'CONSUMPTION'
                 AND t.transaction_type = 'STOCK_OUT'
                THEN t.quantity ELSE 0
            END
        ), 0) AS "consumptionOutQuantity",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'TRANSFER'
                 AND t.transaction_purpose = 'TRANSFER'
                 AND t.transaction_type = 'STOCK_IN'
                THEN t.quantity ELSE 0
            END
        ), 0) AS "transferInQuantity",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'TRANSFER'
                 AND t.transaction_purpose = 'TRANSFER'
                 AND t.transaction_type = 'STOCK_OUT'
                THEN t.quantity ELSE 0
            END
        ), 0) AS "transferOutQuantity",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'ADJUSTMENT'
                 AND t.transaction_purpose = 'ADJUSTMENT'
                 AND t.transaction_type = 'ADJUSTMENT_IN'
                THEN t.quantity ELSE 0
            END
        ), 0) AS "adjustmentInQuantity",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'ADJUSTMENT'
                 AND t.transaction_purpose = 'ADJUSTMENT'
                 AND t.transaction_type = 'ADJUSTMENT_OUT'
                THEN t.quantity ELSE 0
            END
        ), 0) AS "adjustmentOutQuantity",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'EXPIRED_WRITE_OFF'
                 AND t.transaction_purpose = 'EXPIRED_WRITE_OFF'
                 AND t.transaction_type = 'EXPIRED_WRITE_OFF'
                THEN t.quantity ELSE 0
            END
        ), 0) AS "expiredWriteOffQuantity",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'REVERSAL'
                 AND t.transaction_type IN ('STOCK_IN', 'ADJUSTMENT_IN')
                THEN t.quantity ELSE 0
            END
        ), 0) AS "reversalInQuantity",

        COALESCE(SUM(
            CASE
                WHEN t.movement_origin = 'REVERSAL'
                 AND t.transaction_type IN ('STOCK_OUT', 'ADJUSTMENT_OUT')
                THEN t.quantity ELSE 0
            END
        ), 0) AS "reversalOutQuantity"

    FROM medicine_stock_transactions t

    INNER JOIN medicine_inventory i
        ON i.inventory_id = t.inventory_id

    WHERE i.inventory_classification = 'OPERATIONAL'

      AND t.transaction_date >= :startDate
      AND t.transaction_date < :endDate

      AND (:facilityId IS NULL
           OR i.facility_id = :facilityId)

      AND (:medicineId IS NULL
           OR i.medicine_id = :medicineId)

    GROUP BY 1

    ORDER BY 1 ASC
    """, nativeQuery = true)
    List<StockMovementTrendProjection> findStockMovementTrends(
            @Param("startDate") OffsetDateTime startDate,
            @Param("endDate") OffsetDateTime endDate,
            @Param("aggregation") String aggregation,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    @Query(value = """
    SELECT
        COUNT(DISTINCT medicine_id)
            AS "totalMedicinesAnalysed",

        COUNT(*) FILTER (
            WHERE risk_level = 'CRITICAL'
        ) AS "criticalRiskCount",

        COUNT(*) FILTER (
            WHERE risk_level = 'HIGH'
        ) AS "highRiskCount",

        COUNT(*) FILTER (
            WHERE risk_level = 'MEDIUM'
        ) AS "mediumRiskCount",

        COUNT(*) FILTER (
            WHERE risk_level = 'LOW'
        ) AS "lowRiskCount",

        COUNT(*) FILTER (
            WHERE risk_level = 'UNDETERMINED'
        ) AS "undeterminedRiskCount",

        COUNT(*) FILTER (
            WHERE analysis_status = 'INSUFFICIENT_DATA'
        ) AS "insufficientDataCount",

        COUNT(*) FILTER (
            WHERE zero_stock_warning = TRUE
        ) AS "zeroStockWarningCount"

    FROM medicine_demand_analysis_results

    WHERE run_id = :runId

      AND (:facilityId IS NULL
           OR facility_id = :facilityId)

      AND (:medicineId IS NULL
           OR medicine_id = :medicineId)

    """, nativeQuery = true)
    StockRiskTotalsProjection getStockRiskTotals(
            @Param("runId") UUID runId,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    @Query(value = """
    SELECT
        r.facility_id AS "facilityId",

        f.facility_name AS "facilityName",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'CRITICAL'
        ) AS "criticalRiskCount",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'HIGH'
        ) AS "highRiskCount",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'MEDIUM'
        ) AS "mediumRiskCount",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'LOW'
        ) AS "lowRiskCount",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'UNDETERMINED'
        ) AS "undeterminedRiskCount"

    FROM medicine_demand_analysis_results r

    INNER JOIN healthcare_facilities f
        ON f.facility_id = r.facility_id

    WHERE r.run_id = :runId

      AND (:facilityId IS NULL
           OR r.facility_id = :facilityId)

      AND (:medicineId IS NULL
           OR r.medicine_id = :medicineId)

    GROUP BY r.facility_id, f.facility_name

    ORDER BY f.facility_name ASC

    """, nativeQuery = true)
    List<FacilityRiskProjection> getFacilityRiskDistribution(
            @Param("runId") UUID runId,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );

    @Query(value = """
    SELECT
        r.medicine_id AS "medicineId",

        m.generic_name AS "medicineName",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'CRITICAL'
        ) AS "criticalRiskCount",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'HIGH'
        ) AS "highRiskCount",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'MEDIUM'
        ) AS "mediumRiskCount",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'LOW'
        ) AS "lowRiskCount",

        COUNT(*) FILTER (
            WHERE r.risk_level = 'UNDETERMINED'
        ) AS "undeterminedRiskCount"

    FROM medicine_demand_analysis_results r

    INNER JOIN medicines m
        ON m.medicine_id = r.medicine_id

    WHERE r.run_id = :runId

      AND (:facilityId IS NULL
           OR r.facility_id = :facilityId)

      AND (:medicineId IS NULL
           OR r.medicine_id = :medicineId)

    GROUP BY r.medicine_id, m.generic_name

    ORDER BY m.generic_name ASC

    """, nativeQuery = true)
    List<MedicineRiskProjection> getMedicineRiskDistribution(
            @Param("runId") UUID runId,
            @Param("facilityId") UUID facilityId,
            @Param("medicineId") UUID medicineId
    );


}