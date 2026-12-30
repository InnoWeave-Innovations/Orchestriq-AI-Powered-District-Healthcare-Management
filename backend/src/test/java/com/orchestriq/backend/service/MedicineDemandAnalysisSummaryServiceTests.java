
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.MedicineDemandAnalysisSummaryResponse;
import com.orchestriq.backend.entity.MedicineDemandAnalysisResult;
import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import com.orchestriq.backend.entity.MedicineDemandAnalysisSpike;
import com.orchestriq.backend.repository.MedicineDemandAnalysisResultRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisRunRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisSpikeRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineDemandAnalysisSummaryServiceTests {

    @Mock
    private MedicineDemandAnalysisRunRepository runRepository;

    @Mock
    private MedicineDemandAnalysisResultRepository resultRepository;

    @Mock
    private MedicineDemandAnalysisSpikeRepository spikeRepository;

    private MedicineDemandAnalysisSummaryService summaryService;

    private UUID facilityId;
    private UUID anotherFacilityId;
    private UUID medicineId;

    @BeforeEach
    void setUp() {
        summaryService = new MedicineDemandAnalysisSummaryService(
                runRepository,
                resultRepository,
                spikeRepository
        );

        facilityId = UUID.randomUUID();
        anotherFacilityId = UUID.randomUUID();
        medicineId = UUID.randomUUID();
    }

    private MedicineDemandAnalysisRun successfulRun(
            UUID runId,
            UUID scopedFacilityId,
            OffsetDateTime createdAt
    ) {
        MedicineDemandAnalysisRun run =
                mock(MedicineDemandAnalysisRun.class);

        lenient().when(run.getRunId()).thenReturn(runId);
        lenient().when(run.getFacilityId()).thenReturn(scopedFacilityId);
        lenient().when(run.getCreatedAt()).thenReturn(createdAt);

        return run;
    }

    private MedicineDemandAnalysisResult result(
            UUID resultId,
            UUID resultFacilityId,
            UUID resultMedicineId,
            String riskLevel,
            String analysisStatus,
            boolean zeroStock
    ) {
        MedicineDemandAnalysisResult result =
                mock(MedicineDemandAnalysisResult.class);

        lenient().when(result.getResultId()).thenReturn(resultId);
        lenient().when(result.getFacilityId()).thenReturn(resultFacilityId);
        lenient().when(result.getMedicineId()).thenReturn(resultMedicineId);
        lenient().when(result.getRiskLevel()).thenReturn(riskLevel);
        lenient().when(result.getAnalysisStatus()).thenReturn(analysisStatus);
        lenient().when(result.isZeroStockWarning()).thenReturn(zeroStock);

        return result;
    }

    @Test
    void districtSummaryCountsResultsAndRiskCategories() {

        UUID runId = UUID.randomUUID();

        MedicineDemandAnalysisRun run = successfulRun(
                runId,
                null,
                OffsetDateTime.now()
        );

        when(runRepository.findByStatusOrderByCreatedAtAsc(
                MedicineDemandAnalysisRun.STATUS_SUCCESS
        )).thenReturn(List.of(run));

        MedicineDemandAnalysisResult critical = result(
                UUID.randomUUID(),
                facilityId,
                medicineId,
                MedicineDemandAnalysisResult.RISK_CRITICAL,
                MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA,
                false
        );

        MedicineDemandAnalysisResult high = result(
                UUID.randomUUID(),
                facilityId,
                UUID.randomUUID(),
                MedicineDemandAnalysisResult.RISK_HIGH,
                MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA,
                false
        );

        MedicineDemandAnalysisResult insufficient = result(
                UUID.randomUUID(),
                anotherFacilityId,
                UUID.randomUUID(),
                MedicineDemandAnalysisResult.RISK_UNDETERMINED,
                MedicineDemandAnalysisResult.STATUS_INSUFFICIENT_DATA,
                true
        );

        when(resultRepository.findByRunId(runId))
                .thenReturn(List.of(critical, high, insufficient));

        MedicineDemandAnalysisSummaryResponse response =
                summaryService.getSummary(null);

        assertEquals(runId, response.runId());
        assertEquals(2, response.totalFacilitiesAnalysed());
        assertEquals(3, response.totalMedicinesAnalysed());

        assertEquals(1, response.criticalRiskCount());
        assertEquals(1, response.highRiskCount());
        assertEquals(0, response.mediumRiskCount());
        assertEquals(0, response.lowRiskCount());
        assertEquals(1, response.undeterminedRiskCount());

        assertEquals(1, response.insufficientDataCount());
        assertEquals(1, response.zeroStockWarningCount());

        assertEquals(0, response.spikeEventCount());
        assertEquals(0, response.medicinesWithSpikesCount());

        verify(resultRepository).findByRunId(runId);
        verify(spikeRepository).findByResultIdIn(anySet());
    }

    @Test
    void hospitalSummaryIncludesOnlyItsFacilityResults() {

        UUID runId = UUID.randomUUID();

        MedicineDemandAnalysisRun run = successfulRun(
                runId,
                null,
                OffsetDateTime.now()
        );

        when(runRepository.findByStatusOrderByCreatedAtAsc(
                MedicineDemandAnalysisRun.STATUS_SUCCESS
        )).thenReturn(List.of(run));

        when(resultRepository.existsByRunIdAndFacilityId(
                runId,
                facilityId
        )).thenReturn(true);

        MedicineDemandAnalysisResult ownResult = result(
                UUID.randomUUID(),
                facilityId,
                medicineId,
                MedicineDemandAnalysisResult.RISK_HIGH,
                MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA,
                false
        );

        MedicineDemandAnalysisResult otherResult = result(
                UUID.randomUUID(),
                anotherFacilityId,
                UUID.randomUUID(),
                MedicineDemandAnalysisResult.RISK_CRITICAL,
                MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA,
                true
        );

        when(resultRepository.findByRunId(runId))
                .thenReturn(List.of(ownResult, otherResult));

        MedicineDemandAnalysisSummaryResponse response =
                summaryService.getSummary(facilityId);

        assertEquals(runId, response.runId());
        assertEquals(1, response.totalFacilitiesAnalysed());
        assertEquals(1, response.totalMedicinesAnalysed());

        assertEquals(0, response.criticalRiskCount());
        assertEquals(1, response.highRiskCount());
        assertEquals(0, response.zeroStockWarningCount());

        verify(resultRepository).existsByRunIdAndFacilityId(
                runId,
                facilityId
        );
    }

    @Test
    void summaryCountsSpikeEventsAndDistinctAffectedMedicines() {

        UUID runId = UUID.randomUUID();

        MedicineDemandAnalysisRun run = successfulRun(
                runId,
                null,
                OffsetDateTime.now()
        );

        when(runRepository.findByStatusOrderByCreatedAtAsc(
                MedicineDemandAnalysisRun.STATUS_SUCCESS
        )).thenReturn(List.of(run));

        UUID firstResultId = UUID.randomUUID();
        UUID secondResultId = UUID.randomUUID();

        MedicineDemandAnalysisResult first = result(
                firstResultId,
                facilityId,
                medicineId,
                MedicineDemandAnalysisResult.RISK_MEDIUM,
                MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA,
                false
        );

        MedicineDemandAnalysisResult second = result(
                secondResultId,
                anotherFacilityId,
                medicineId,
                MedicineDemandAnalysisResult.RISK_LOW,
                MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA,
                false
        );

        when(resultRepository.findByRunId(runId))
                .thenReturn(List.of(first, second));

        MedicineDemandAnalysisSpike spikeOne =
                mock(MedicineDemandAnalysisSpike.class);

        MedicineDemandAnalysisSpike spikeTwo =
                mock(MedicineDemandAnalysisSpike.class);

        MedicineDemandAnalysisSpike spikeThree =
                mock(MedicineDemandAnalysisSpike.class);

        when(spikeOne.getResultId()).thenReturn(firstResultId);
        when(spikeTwo.getResultId()).thenReturn(firstResultId);
        when(spikeThree.getResultId()).thenReturn(secondResultId);

        when(spikeRepository.findByResultIdIn(
                Set.of(firstResultId, secondResultId)
        )).thenReturn(List.of(spikeOne, spikeTwo, spikeThree));

        MedicineDemandAnalysisSummaryResponse response =
                summaryService.getSummary(null);

        assertEquals(3, response.spikeEventCount());
        assertEquals(1, response.medicinesWithSpikesCount());
    }

    @Test
    void returnsEmptySummaryWhenNoSuccessfulRunExists() {

        when(runRepository.findByStatusOrderByCreatedAtAsc(
                MedicineDemandAnalysisRun.STATUS_SUCCESS
        )).thenReturn(List.of());

        MedicineDemandAnalysisSummaryResponse response =
                summaryService.getSummary(null);

        assertNull(response.runId());
        assertNull(response.latestRun());

        assertEquals(0, response.totalFacilitiesAnalysed());
        assertEquals(0, response.totalMedicinesAnalysed());

        assertEquals(0, response.criticalRiskCount());
        assertEquals(0, response.highRiskCount());
        assertEquals(0, response.mediumRiskCount());
        assertEquals(0, response.lowRiskCount());
        assertEquals(0, response.undeterminedRiskCount());

        assertEquals(0, response.insufficientDataCount());
        assertEquals(0, response.zeroStockWarningCount());

        assertEquals(0, response.spikeEventCount());
        assertEquals(0, response.medicinesWithSpikesCount());

        verifyNoInteractions(resultRepository, spikeRepository);
    }

    @Test
    void selectsLatestVisibleSuccessfulDistrictRun() {

        MedicineDemandAnalysisRun olderRun = successfulRun(
                UUID.randomUUID(),
                null,
                OffsetDateTime.now().minusDays(2)
        );

        MedicineDemandAnalysisRun newerRun = successfulRun(
                UUID.randomUUID(),
                null,
                OffsetDateTime.now()
        );

        MedicineDemandAnalysisRun hospitalRun = successfulRun(
                UUID.randomUUID(),
                facilityId,
                OffsetDateTime.now().plusDays(1)
        );

        when(runRepository.findByStatusOrderByCreatedAtAsc(
                MedicineDemandAnalysisRun.STATUS_SUCCESS
        )).thenReturn(List.of(
                olderRun,
                newerRun,
                hospitalRun
        ));

        when(resultRepository.findByRunId(newerRun.getRunId()))
                .thenReturn(List.of());

        MedicineDemandAnalysisSummaryResponse response =
                summaryService.getSummary(null);

        assertEquals(newerRun.getRunId(), response.runId());

        verify(resultRepository).findByRunId(newerRun.getRunId());
        verify(resultRepository, never())
                .findByRunId(olderRun.getRunId());
        verify(resultRepository, never())
                .findByRunId(hospitalRun.getRunId());
    }

    @Test
    void hospitalDoesNotReceiveSummaryWhenNoVisibleRunExists() {

        MedicineDemandAnalysisRun districtRun = successfulRun(
                UUID.randomUUID(),
                null,
                OffsetDateTime.now()
        );

        when(runRepository.findByStatusOrderByCreatedAtAsc(
                MedicineDemandAnalysisRun.STATUS_SUCCESS
        )).thenReturn(List.of(districtRun));

        when(resultRepository.existsByRunIdAndFacilityId(
                districtRun.getRunId(),
                facilityId
        )).thenReturn(false);

        MedicineDemandAnalysisSummaryResponse response =
                summaryService.getSummary(facilityId);

        assertNull(response.runId());
        assertEquals(0, response.totalFacilitiesAnalysed());
        assertEquals(0, response.totalMedicinesAnalysed());

        verify(resultRepository, never())
                .findByRunId(districtRun.getRunId());
    }
}
