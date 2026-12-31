
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.MedicineDemandAnalysisRunResponse;
import com.orchestriq.backend.dto.MedicineDemandAnalysisSummaryResponse;
import com.orchestriq.backend.dto.analytics.*;
import com.orchestriq.backend.repository.MedicineAnalyticsRepository;
import com.orchestriq.backend.repository.MedicineStockTransferRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineAnalyticsServiceTests {

    @Mock
    private MedicineAnalyticsRepository analyticsRepository;

    @Mock
    private MedicineDemandAnalysisSummaryService
            demandAnalysisSummaryService;

    @Mock
    private MedicineStockTransferRepository transferRepository;

    private MedicineAnalyticsService analyticsService;

    private final UUID facilityId = UUID.randomUUID();
    private final UUID medicineId = UUID.randomUUID();

    @BeforeEach
    void setUp() {

        analyticsService = new MedicineAnalyticsService(
                analyticsRepository,
                demandAnalysisSummaryService,
                transferRepository
        );
    }

    // =========================================================
    // STOCK SUMMARY
    // =========================================================

    @Test
    void shouldReturnStockSummary() {

        var totals =
                mock(MedicineAnalyticsRepository.StockTotalsProjection.class);

        when(totals.getTotalUsableStock()).thenReturn(470L);
        when(totals.getNearExpiryStock()).thenReturn(20L);
        when(totals.getExpiredStock()).thenReturn(10L);
        when(totals.getFacilityCount()).thenReturn(2L);
        when(totals.getMedicineCount()).thenReturn(1L);

        when(analyticsRepository.getStockTotals(
                any(LocalDate.class),
                any(LocalDate.class),
                eq(facilityId),
                eq(medicineId)
        )).thenReturn(totals);

        var facility =
                mock(MedicineAnalyticsRepository.FacilityStockProjection.class);

        when(facility.getFacilityId()).thenReturn(facilityId);
        when(facility.getFacilityName()).thenReturn("Adyar PHC");
        when(facility.getTotalUsableStock()).thenReturn(470L);

        var medicine =
                mock(MedicineAnalyticsRepository.MedicineStockProjection.class);

        when(medicine.getMedicineId()).thenReturn(medicineId);
        when(medicine.getMedicineName()).thenReturn("Paracetamol");
        when(medicine.getTotalUsableStock()).thenReturn(470L);

        when(analyticsRepository.getFacilityStockDistribution(
                any(LocalDate.class),
                eq(facilityId),
                eq(medicineId)
        )).thenReturn(List.of(facility));

        when(analyticsRepository.getMedicineStockDistribution(
                any(LocalDate.class),
                eq(facilityId),
                eq(medicineId)
        )).thenReturn(List.of(medicine));

        MedicineStockSummaryResponse response =
                analyticsService.getStockSummary(
                        facilityId,
                        medicineId
                );

        assertEquals(470L, response.totalUsableStock());
        assertEquals(20L, response.nearExpiryStock());
        assertEquals(10L, response.expiredStock());
        assertEquals(2L, response.facilityCount());
        assertEquals(1L, response.medicineCount());

        assertEquals(1, response.stockByFacility().size());
        assertEquals("Adyar PHC",
                response.stockByFacility().getFirst().facilityName());

        assertEquals(1, response.stockByMedicine().size());
        assertEquals("Paracetamol",
                response.stockByMedicine().getFirst().medicineName());
    }

    // =========================================================
    // EXPIRY SUMMARY
    // =========================================================

    @Test
    void shouldRejectNegativeExpiryPage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> analyticsService.getExpirySummary(
                        null, null, -1, 10
                )
        );

        verifyNoInteractions(analyticsRepository);
    }

    @Test
    void shouldRejectInvalidExpiryPageSize() {

        assertThrows(
                IllegalArgumentException.class,
                () -> analyticsService.getExpirySummary(
                        null, null, 0, 101
                )
        );

        verifyNoInteractions(analyticsRepository);
    }

    @Test
    void shouldReturnExpirySummaryWithEmptyBatchPages() {

        var totals =
                mock(MedicineAnalyticsRepository.StockTotalsProjection.class);

        when(totals.getTotalUsableStock()).thenReturn(470L);
        when(totals.getNearExpiryStock()).thenReturn(0L);
        when(totals.getExpiredStock()).thenReturn(0L);

        when(analyticsRepository.getStockTotals(
                any(LocalDate.class),
                any(LocalDate.class),
                isNull(),
                isNull()
        )).thenReturn(totals);

        when(analyticsRepository.findNearExpiryBatches(
                any(LocalDate.class),
                any(LocalDate.class),
                isNull(),
                isNull(),
                any(PageRequest.class)
        )).thenReturn(new PageImpl<>(
                List.of(),
                PageRequest.of(0, 10),
                0
        ));

        when(analyticsRepository.findExpiredBatches(
                any(LocalDate.class),
                isNull(),
                isNull(),
                any(PageRequest.class)
        )).thenReturn(new PageImpl<>(
                List.of(),
                PageRequest.of(0, 10),
                0
        ));

        MedicineExpirySummaryResponse response =
                analyticsService.getExpirySummary(
                        null, null, 0, 10
                );

        assertEquals(470L, response.totalUsableStock());
        assertEquals(90, response.nearExpiryThresholdDays());

        assertTrue(response.nearExpiryBatches().content().isEmpty());
        assertTrue(response.expiredBatches().content().isEmpty());
    }

    // =========================================================
    // CONSUMPTION TRENDS
    // =========================================================

    @Test
    void shouldUseDailyConsumptionAggregation() {

        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);

        var projection =
                mock(MedicineAnalyticsRepository.ConsumptionTrendProjection.class);

        when(projection.getPeriodStart())
                .thenReturn(LocalDate.of(2026, 12, 5));

        when(projection.getQuantityConsumed()).thenReturn(250L);

        when(analyticsRepository.findConsumptionTrends(
                any(OffsetDateTime.class),
                any(OffsetDateTime.class),
                eq("day"),
                isNull(),
                isNull()
        )).thenReturn(List.of(projection));

        MedicineConsumptionTrendResponse response =
                analyticsService.getConsumptionTrends(
                        start, end, null, null
                );

        assertEquals("DAY", response.aggregation());
        assertEquals(250L,
                response.data().getFirst().quantityConsumed());

        ZoneId zone = ZoneId.of("Asia/Kolkata");

        verify(analyticsRepository).findConsumptionTrends(
                start.atStartOfDay(zone).toOffsetDateTime(),
                end.plusDays(1).atStartOfDay(zone).toOffsetDateTime(),
                "day",
                null,
                null
        );
    }

    @Test
    void shouldUseWeeklyConsumptionAggregation() {

        LocalDate start = LocalDate.of(2026, 7, 1);
        LocalDate end = LocalDate.of(2026, 8, 30);

        when(analyticsRepository.findConsumptionTrends(
                any(OffsetDateTime.class),
                any(OffsetDateTime.class),
                eq("week"),
                isNull(),
                isNull()
        )).thenReturn(List.of());

        var response = analyticsService.getConsumptionTrends(
                start, end, null, null
        );

        assertEquals("WEEK", response.aggregation());
    }

    @Test
    void shouldUseMonthlyConsumptionAggregation() {

        LocalDate start = LocalDate.of(2025, 1, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);

        when(analyticsRepository.findConsumptionTrends(
                any(OffsetDateTime.class),
                any(OffsetDateTime.class),
                eq("month"),
                isNull(),
                isNull()
        )).thenReturn(List.of());

        var response = analyticsService.getConsumptionTrends(
                start, end, null, null
        );

        assertEquals("MONTH", response.aggregation());
    }

    @Test
    void shouldRejectInvalidConsumptionDateRange() {

        assertThrows(
                IllegalArgumentException.class,
                () -> analyticsService.getConsumptionTrends(
                        LocalDate.of(2026, 12, 31),
                        LocalDate.of(2026, 12, 1),
                        null,
                        null
                )
        );

        verifyNoInteractions(analyticsRepository);
    }

    // =========================================================
    // STOCK MOVEMENT TRENDS
    // =========================================================

    @Test
    void shouldReturnStockMovementTrends() {

        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);

        var projection =
                mock(MedicineAnalyticsRepository.StockMovementTrendProjection.class);

        when(projection.getPeriodStart())
                .thenReturn(LocalDate.of(2026, 12, 4));

        when(projection.getReceiptInQuantity()).thenReturn(700L);
        when(projection.getConsumptionOutQuantity()).thenReturn(250L);
        when(projection.getTransferInQuantity()).thenReturn(50L);
        when(projection.getTransferOutQuantity()).thenReturn(50L);
        when(projection.getAdjustmentInQuantity()).thenReturn(50L);
        when(projection.getAdjustmentOutQuantity()).thenReturn(30L);
        when(projection.getExpiredWriteOffQuantity()).thenReturn(0L);
        when(projection.getReversalInQuantity()).thenReturn(10L);
        when(projection.getReversalOutQuantity()).thenReturn(5L);

        when(analyticsRepository.findStockMovementTrends(
                any(OffsetDateTime.class),
                any(OffsetDateTime.class),
                eq("day"),
                isNull(),
                isNull()
        )).thenReturn(List.of(projection));

        var response = analyticsService.getStockMovementTrends(
                start, end, null, null
        );

        assertEquals("DAY", response.aggregation());

        var period = response.data().getFirst();

        assertEquals(700L, period.receiptInQuantity());
        assertEquals(250L, period.consumptionOutQuantity());
        assertEquals(50L, period.transferInQuantity());
        assertEquals(50L, period.transferOutQuantity());
        assertEquals(50L, period.adjustmentInQuantity());
        assertEquals(30L, period.adjustmentOutQuantity());
        assertEquals(10L, period.reversalInQuantity());
        assertEquals(5L, period.reversalOutQuantity());
    }

    @Test
    void shouldRejectInvalidStockMovementDateRange() {

        assertThrows(
                IllegalArgumentException.class,
                () -> analyticsService.getStockMovementTrends(
                        LocalDate.of(2026, 12, 31),
                        LocalDate.of(2026, 12, 1),
                        null,
                        null
                )
        );

        verifyNoInteractions(analyticsRepository);
    }

    // =========================================================
    // STOCK RISK SUMMARY
    // =========================================================

    @Test
    void shouldReturnEmptyRiskSummaryWhenNoAnalysisExists() {

        var emptySummary =
                new MedicineDemandAnalysisSummaryResponse(
                        null,
                        null,
                        0, 0,
                        0, 0, 0, 0, 0,
                        0, 0,
                        0, 0
                );

        when(demandAnalysisSummaryService.getSummary(null))
                .thenReturn(emptySummary);

        var response = analyticsService.getStockRiskSummary(
                null, null, null
        );

        assertNull(response.analysisRunId());
        assertNull(response.analysisDate());

        assertEquals(0L, response.totalMedicinesAnalysed());
        assertTrue(response.riskByFacility().isEmpty());
        assertTrue(response.riskByMedicine().isEmpty());

        verifyNoInteractions(analyticsRepository);
    }

    // =========================================================
    // TRANSFER SUMMARY
    // =========================================================

    @Test
    void shouldRejectInvalidTransferDateRange() {

        assertThrows(
                IllegalArgumentException.class,
                () -> analyticsService.getTransferSummary(
                        LocalDate.of(2026, 12, 31),
                        LocalDate.of(2026, 12, 1),
                        null,
                        null
                )
        );

        verifyNoInteractions(transferRepository);
    }

    @Test
    void shouldReturnTransferSummary() {

        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);

        var totals =
                mock(MedicineStockTransferRepository.TransferSummaryProjection.class);

        when(totals.getTotalTransferRequests()).thenReturn(3L);
        when(totals.getPendingTransfers()).thenReturn(0L);
        when(totals.getApprovedTransfers()).thenReturn(1L);
        when(totals.getRejectedTransfers()).thenReturn(0L);
        when(totals.getDispatchedTransfers()).thenReturn(2L);
        when(totals.getPartiallyReceivedTransfers()).thenReturn(0L);
        when(totals.getCompletedTransfers()).thenReturn(2L);
        when(totals.getTotalDispatchedQuantity()).thenReturn(70L);
        when(totals.getTotalReceivedQuantity()).thenReturn(70L);

        when(transferRepository.getTransferSummary(
                any(OffsetDateTime.class),
                any(OffsetDateTime.class),
                isNull(),
                isNull()
        )).thenReturn(totals);

        var donor =
                mock(MedicineStockTransferRepository.DonorActivityProjection.class);

        when(donor.getFacilityId()).thenReturn(facilityId);
        when(donor.getFacilityName()).thenReturn("Adyar PHC");
        when(donor.getDispatchedTransferCount()).thenReturn(2L);
        when(donor.getDispatchedQuantity()).thenReturn(70L);

        var recipient =
                mock(MedicineStockTransferRepository.RecipientActivityProjection.class);

        when(recipient.getFacilityId()).thenReturn(medicineId);
        when(recipient.getFacilityName()).thenReturn("Chennai North PHC");
        when(recipient.getReceivedTransferCount()).thenReturn(2L);
        when(recipient.getReceivedQuantity()).thenReturn(70L);

        when(transferRepository.getDonorActivity(
                any(OffsetDateTime.class),
                any(OffsetDateTime.class),
                isNull(),
                isNull()
        )).thenReturn(List.of(donor));

        when(transferRepository.getRecipientActivity(
                any(OffsetDateTime.class),
                any(OffsetDateTime.class),
                isNull(),
                isNull()
        )).thenReturn(List.of(recipient));

        var response = analyticsService.getTransferSummary(
                start, end, null, null
        );

        assertEquals(3L, response.totalTransferRequests());
        assertEquals(2L, response.dispatchedTransfers());
        assertEquals(2L, response.completedTransfers());

        assertEquals(70L, response.totalDispatchedQuantity());
        assertEquals(70L, response.totalReceivedQuantity());

        assertEquals(1, response.donorActivity().size());
        assertEquals(1, response.recipientActivity().size());

        assertEquals("Adyar PHC",
                response.donorActivity().getFirst().facilityName());

        assertEquals("Chennai North PHC",
                response.recipientActivity().getFirst().facilityName());
    }
}
