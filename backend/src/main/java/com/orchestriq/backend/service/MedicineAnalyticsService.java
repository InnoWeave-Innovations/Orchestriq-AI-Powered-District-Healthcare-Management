package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.MedicineDemandAnalysisSummaryResponse;
import com.orchestriq.backend.dto.analytics.*;

import com.orchestriq.backend.repository.MedicineAnalyticsRepository;
import com.orchestriq.backend.dto.analytics.MedicineTransferSummaryResponse;
import com.orchestriq.backend.repository.MedicineStockTransferRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class MedicineAnalyticsService {

    private static final int NEAR_EXPIRY_THRESHOLD_DAYS = 90;

    private final MedicineAnalyticsRepository analyticsRepository;
    private final MedicineDemandAnalysisSummaryService
            demandAnalysisSummaryService;
    private final MedicineStockTransferRepository transferRepository;

    public MedicineAnalyticsService(
            MedicineAnalyticsRepository analyticsRepository,
            MedicineDemandAnalysisSummaryService demandAnalysisSummaryService, MedicineStockTransferRepository transferRepository
    ) {
        this.analyticsRepository = analyticsRepository;
        this.demandAnalysisSummaryService = demandAnalysisSummaryService;
        this.transferRepository = transferRepository;
    }

    // =========================================================
    // STOCK SUMMARY
    // =========================================================

    @Transactional(readOnly = true)
    public MedicineStockSummaryResponse getStockSummary(
            UUID facilityId,
            UUID medicineId
    ) {

        LocalDate currentDate = LocalDate.now();

        LocalDate nearExpiryDate = currentDate.plusDays(
                NEAR_EXPIRY_THRESHOLD_DAYS
        );

        MedicineAnalyticsRepository.StockTotalsProjection totals =
                analyticsRepository.getStockTotals(
                        currentDate,
                        nearExpiryDate,
                        facilityId,
                        medicineId
                );

        List<MedicineStockSummaryResponse.FacilityStockSummary>
                facilityDistribution =
                analyticsRepository.getFacilityStockDistribution(
                                currentDate,
                                facilityId,
                                medicineId
                        ).stream()
                        .map(item ->
                                new MedicineStockSummaryResponse
                                        .FacilityStockSummary(
                                        item.getFacilityId(),
                                        item.getFacilityName(),
                                        safeValue(
                                                item.getTotalUsableStock()
                                        )
                                )
                        )
                        .toList();

        List<MedicineStockSummaryResponse.MedicineStockDistribution>
                medicineDistribution =
                analyticsRepository.getMedicineStockDistribution(
                                currentDate,
                                facilityId,
                                medicineId
                        ).stream()
                        .map(item ->
                                new MedicineStockSummaryResponse
                                        .MedicineStockDistribution(
                                        item.getMedicineId(),
                                        item.getMedicineName(),
                                        safeValue(
                                                item.getTotalUsableStock()
                                        )
                                )
                        )
                        .toList();

        return new MedicineStockSummaryResponse(
                safeValue(totals.getTotalUsableStock()),
                safeValue(totals.getNearExpiryStock()),
                safeValue(totals.getExpiredStock()),
                safeValue(totals.getFacilityCount()),
                safeValue(totals.getMedicineCount()),
                facilityDistribution,
                medicineDistribution
        );
    }

    // =========================================================
    // EXPIRY SUMMARY
    // =========================================================

    @Transactional(readOnly = true)
    public MedicineExpirySummaryResponse getExpirySummary(
            UUID facilityId,
            UUID medicineId,
            int page,
            int size
    ) {

        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page number cannot be negative."
            );
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100."
            );
        }

        LocalDate currentDate = LocalDate.now();

        LocalDate nearExpiryDate = currentDate.plusDays(
                NEAR_EXPIRY_THRESHOLD_DAYS
        );

        MedicineAnalyticsRepository.StockTotalsProjection totals =
                analyticsRepository.getStockTotals(
                        currentDate,
                        nearExpiryDate,
                        facilityId,
                        medicineId
                );

        PageRequest pageable = PageRequest.of(page, size);

        Page<MedicineAnalyticsRepository.ExpiryBatchProjection>
                nearExpiryPage =
                analyticsRepository.findNearExpiryBatches(
                        currentDate,
                        nearExpiryDate,
                        facilityId,
                        medicineId,
                        pageable
                );

        Page<MedicineAnalyticsRepository.ExpiryBatchProjection>
                expiredPage =
                analyticsRepository.findExpiredBatches(
                        currentDate,
                        facilityId,
                        medicineId,
                        pageable
                );

        return new MedicineExpirySummaryResponse(

                safeValue(totals.getTotalUsableStock()),

                safeValue(totals.getNearExpiryStock()),

                safeValue(totals.getExpiredStock()),

                NEAR_EXPIRY_THRESHOLD_DAYS,

                mapBatchPage(nearExpiryPage, currentDate),

                mapBatchPage(expiredPage, currentDate)
        );
    }

    // =========================================================
    // MAP PAGINATED BATCHES
    // =========================================================

    private MedicineExpirySummaryResponse.BatchPage mapBatchPage(
            Page<MedicineAnalyticsRepository.ExpiryBatchProjection> page,
            LocalDate currentDate
    ) {

        List<MedicineExpirySummaryResponse.ExpiryBatch> content =
                page.getContent()
                        .stream()
                        .map(item ->
                                new MedicineExpirySummaryResponse
                                        .ExpiryBatch(
                                        item.getInventoryId(),
                                        item.getFacilityId(),
                                        item.getFacilityName(),
                                        item.getMedicineId(),
                                        item.getMedicineName(),
                                        item.getBatchNumber(),
                                        item.getExpiryDate(),
                                        item.getAvailableQuantity(),
                                        ChronoUnit.DAYS.between(
                                                currentDate,
                                                item.getExpiryDate()
                                        )
                                )
                        )
                        .toList();

        return new MedicineExpirySummaryResponse.BatchPage(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    // =========================================================
// CONSUMPTION TRENDS
// =========================================================

    @Transactional(readOnly = true)
    public MedicineConsumptionTrendResponse getConsumptionTrends(
            LocalDate startDate,
            LocalDate endDate,
            UUID facilityId,
            UUID medicineId
    ) {

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Start date and end date are required."
            );
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date."
            );
        }

        long numberOfDays = ChronoUnit.DAYS.between(
                startDate,
                endDate
        ) + 1;

        String aggregation;

        if (numberOfDays <= 31) {
            aggregation = "day";
        } else if (numberOfDays <= 180) {
            aggregation = "week";
        } else {
            aggregation = "month";
        }

        ZoneId businessZone = ZoneId.of("Asia/Kolkata");

        OffsetDateTime startDateTime =
                startDate.atStartOfDay(businessZone).toOffsetDateTime();

        OffsetDateTime endDateTime =
                endDate.plusDays(1)
                        .atStartOfDay(businessZone)
                        .toOffsetDateTime();

        List<MedicineConsumptionTrendResponse.ConsumptionPeriod> data =
                analyticsRepository.findConsumptionTrends(
                                startDateTime,
                                endDateTime,
                                aggregation,
                                facilityId,
                                medicineId
                        )
                        .stream()
                        .map(item ->
                                new MedicineConsumptionTrendResponse
                                        .ConsumptionPeriod(
                                        item.getPeriodStart(),
                                        safeValue(item.getQuantityConsumed())
                                )
                        )
                        .toList();

        return new MedicineConsumptionTrendResponse(
                startDate,
                endDate,
                aggregation.toUpperCase(),
                data
        );
    }

    public MedicineStockMovementTrendResponse getStockMovementTrends(
            LocalDate startDate,
            LocalDate endDate,
            UUID facilityId,
            UUID medicineId
    ) {

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Start date and end date are required"
            );
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date"
            );
        }

        long durationDays =
                ChronoUnit.DAYS.between(startDate, endDate) + 1;

        String aggregation;

        if (durationDays <= 31) {
            aggregation = "day";
        } else if (durationDays <= 180) {
            aggregation = "week";
        } else {
            aggregation = "month";
        }

        ZoneId zone = ZoneId.of("Asia/Kolkata");

        OffsetDateTime startDateTime =
                startDate.atStartOfDay(zone).toOffsetDateTime();

        OffsetDateTime endDateTime =
                endDate.plusDays(1)
                        .atStartOfDay(zone)
                        .toOffsetDateTime();

        List<MedicineAnalyticsRepository.StockMovementTrendProjection>
                projections =
                analyticsRepository.findStockMovementTrends(
                        startDateTime,
                        endDateTime,
                        aggregation,
                        facilityId,
                        medicineId
                );

        List<MedicineStockMovementTrendResponse.StockMovementPeriod>
                periods = projections.stream()
                .map(row ->
                        new MedicineStockMovementTrendResponse.StockMovementPeriod(
                                row.getPeriodStart(),
                                safeValue(row.getReceiptInQuantity()),
                                safeValue(row.getConsumptionOutQuantity()),
                                safeValue(row.getTransferInQuantity()),
                                safeValue(row.getTransferOutQuantity()),
                                safeValue(row.getAdjustmentInQuantity()),
                                safeValue(row.getAdjustmentOutQuantity()),
                                safeValue(row.getExpiredWriteOffQuantity()),
                                safeValue(row.getReversalInQuantity()),
                                safeValue(row.getReversalOutQuantity())
                        )
                )
                .toList();

        return new MedicineStockMovementTrendResponse(
                startDate,
                endDate,
                aggregation.toUpperCase(),
                periods
        );
    }

    @Transactional(readOnly = true)
    public MedicineStockRiskSummaryResponse getStockRiskSummary(
            UUID facilityScope,
            UUID facilityId,
            UUID medicineId
    ) {

        // Retrieve the latest successful analysis using
        // the existing Phase 1 visibility rules.
        MedicineDemandAnalysisSummaryResponse existingSummary =
                demandAnalysisSummaryService.getSummary(facilityScope);

        // No successful analysis available.
        if (existingSummary.runId() == null) {

            return new MedicineStockRiskSummaryResponse(
                    null,
                    null,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    List.of(),
                    List.of()
            );
        }

        UUID runId = existingSummary.runId();

        var totals = analyticsRepository.getStockRiskTotals(
                runId,
                facilityId,
                medicineId
        );

        List<MedicineStockRiskSummaryResponse.FacilityRiskDistribution>
                facilityDistribution =
                analyticsRepository.getFacilityRiskDistribution(
                                runId,
                                facilityId,
                                medicineId
                        ).stream()
                        .map(item ->
                                new MedicineStockRiskSummaryResponse
                                        .FacilityRiskDistribution(
                                        item.getFacilityId(),
                                        item.getFacilityName(),
                                        safeValue(item.getCriticalRiskCount()),
                                        safeValue(item.getHighRiskCount()),
                                        safeValue(item.getMediumRiskCount()),
                                        safeValue(item.getLowRiskCount()),
                                        safeValue(item.getUndeterminedRiskCount())
                                )
                        )
                        .toList();

        List<MedicineStockRiskSummaryResponse.MedicineRiskDistribution>
                medicineDistribution =
                analyticsRepository.getMedicineRiskDistribution(
                                runId,
                                facilityId,
                                medicineId
                        ).stream()
                        .map(item ->
                                new MedicineStockRiskSummaryResponse
                                        .MedicineRiskDistribution(
                                        item.getMedicineId(),
                                        item.getMedicineName(),
                                        safeValue(item.getCriticalRiskCount()),
                                        safeValue(item.getHighRiskCount()),
                                        safeValue(item.getMediumRiskCount()),
                                        safeValue(item.getLowRiskCount()),
                                        safeValue(item.getUndeterminedRiskCount())
                                )
                        )
                        .toList();

        return new MedicineStockRiskSummaryResponse(

                runId,

                existingSummary.latestRun().analysisDate(),

                safeValue(totals.getTotalMedicinesAnalysed()),

                safeValue(totals.getCriticalRiskCount()),
                safeValue(totals.getHighRiskCount()),
                safeValue(totals.getMediumRiskCount()),
                safeValue(totals.getLowRiskCount()),
                safeValue(totals.getUndeterminedRiskCount()),

                safeValue(totals.getInsufficientDataCount()),
                safeValue(totals.getZeroStockWarningCount()),

                facilityDistribution,
                medicineDistribution
        );
    }

    @Transactional(readOnly = true)
    public MedicineTransferSummaryResponse getTransferSummary(
            LocalDate startDate,
            LocalDate endDate,
            UUID facilityId,
            UUID medicineId
    ) {

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Start date and end date are required."
            );
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date."
            );
        }

        ZoneId businessZone = ZoneId.of("Asia/Kolkata");

        OffsetDateTime startDateTime =
                startDate.atStartOfDay(businessZone).toOffsetDateTime();

        OffsetDateTime endDateTime =
                endDate.plusDays(1)
                        .atStartOfDay(businessZone)
                        .toOffsetDateTime();

        MedicineStockTransferRepository.TransferSummaryProjection totals =
                transferRepository.getTransferSummary(
                        startDateTime,
                        endDateTime,
                        facilityId,
                        medicineId
                );

        List<MedicineTransferSummaryResponse.DonorActivity>
                donorActivity =
                transferRepository.getDonorActivity(
                                startDateTime,
                                endDateTime,
                                facilityId,
                                medicineId
                        ).stream()
                        .map(item ->
                                new MedicineTransferSummaryResponse.DonorActivity(
                                        item.getFacilityId(),
                                        item.getFacilityName(),
                                        safeValue(item.getDispatchedTransferCount()),
                                        safeValue(item.getDispatchedQuantity())
                                )
                        )
                        .toList();

        List<MedicineTransferSummaryResponse.RecipientActivity>
                recipientActivity =
                transferRepository.getRecipientActivity(
                                startDateTime,
                                endDateTime,
                                facilityId,
                                medicineId
                        ).stream()
                        .map(item ->
                                new MedicineTransferSummaryResponse.RecipientActivity(
                                        item.getFacilityId(),
                                        item.getFacilityName(),
                                        safeValue(item.getReceivedTransferCount()),
                                        safeValue(item.getReceivedQuantity())
                                )
                        )
                        .toList();

        return new MedicineTransferSummaryResponse(

                startDate,
                endDate,

                safeValue(totals.getTotalTransferRequests()),
                safeValue(totals.getPendingTransfers()),
                safeValue(totals.getApprovedTransfers()),
                safeValue(totals.getRejectedTransfers()),

                safeValue(totals.getDispatchedTransfers()),
                safeValue(totals.getPartiallyReceivedTransfers()),
                safeValue(totals.getCompletedTransfers()),

                safeValue(totals.getTotalDispatchedQuantity()),
                safeValue(totals.getTotalReceivedQuantity()),

                donorActivity,
                recipientActivity
        );
    }

    // =========================================================
    // SAFE NULL HANDLING
    // =========================================================

    private long safeValue(Long value) {
        return value == null ? 0L : value;
    }
}