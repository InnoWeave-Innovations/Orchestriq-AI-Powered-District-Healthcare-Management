
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineDemandAnalysisResult;
import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import com.orchestriq.backend.entity.MedicineRedistributionRecommendation;
import com.orchestriq.backend.entity.MedicineRedistributionRun;
import com.orchestriq.backend.repository.MedicineDemandAnalysisResultRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisRunRepository;
import com.orchestriq.backend.repository.MedicineRedistributionRecommendationRepository;
import com.orchestriq.backend.repository.MedicineRedistributionRunRepository;
import org.springframework.test.util.ReflectionTestUtils;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineRedistributionServiceTests {

    @Mock
    private MedicineDemandAnalysisRunRepository demandRunRepository;

    @Mock
    private MedicineDemandAnalysisResultRepository resultRepository;

    @Mock
    private MedicineRedistributionRunRepository redistributionRunRepository;

    @Mock
    private MedicineRedistributionRecommendationRepository recommendationRepository;

    @Mock
    private HealthcareFacilityRepository facilityRepository;

    private MedicineRedistributionService redistributionService;

    private UUID demandRunId;
    private UUID medicineId;
    private UUID donorFacilityId;
    private UUID recipientFacilityId;

    @BeforeEach
    void setUp() {

        redistributionService = new MedicineRedistributionService(
                demandRunRepository,
                resultRepository,
                redistributionRunRepository,
                recommendationRepository,
                facilityRepository
        );

        demandRunId = UUID.randomUUID();
        medicineId = UUID.randomUUID();
        donorFacilityId = UUID.randomUUID();
        recipientFacilityId = UUID.randomUUID();
    }

    private MedicineDemandAnalysisRun successfulDistrictRun() {

        MedicineDemandAnalysisRun run =
                mock(MedicineDemandAnalysisRun.class);

        lenient().when(run.getRunId()).thenReturn(demandRunId);

        lenient().when(run.getStatus()).thenReturn(
                MedicineDemandAnalysisRun.STATUS_SUCCESS
        );

        lenient().when(run.getRunType()).thenReturn(
                MedicineDemandAnalysisRun.RUN_TYPE_MANUAL_DISTRICT
        );

        lenient().when(run.getFacilityId()).thenReturn(null);

        return run;
    }

    private MedicineDemandAnalysisResult result(
            UUID resultId,
            UUID facilityId,
            UUID resultMedicineId,
            long usableStock,
            Integer reorderLevel,
            Integer maximumStockLevel,
            String riskLevel
    ) {

        MedicineDemandAnalysisResult result =
                mock(MedicineDemandAnalysisResult.class);

        lenient().when(result.getResultId()).thenReturn(resultId);

        lenient().when(result.getRunId()).thenReturn(demandRunId);

        lenient().when(result.getFacilityId()).thenReturn(facilityId);

        lenient().when(result.getMedicineId()).thenReturn(resultMedicineId);

        lenient().when(result.getUsableStock()).thenReturn(usableStock);

        lenient().when(result.getReorderLevel()).thenReturn(reorderLevel);

        lenient().when(result.getMaximumStockLevel())
                .thenReturn(maximumStockLevel);

        lenient().when(result.getStockSettingsStatus()).thenReturn(
                MedicineDemandAnalysisResult.STOCK_SETTINGS_CONFIGURED
        );

        lenient().when(result.getAnalysisStatus()).thenReturn(
                MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA
        );

        lenient().when(result.getRiskLevel()).thenReturn(riskLevel);

        return result;
    }




    private void prepareSuccessfulGeneration(
            List<MedicineDemandAnalysisResult> results
    ) {
        MedicineDemandAnalysisRun demandRun = successfulDistrictRun();

        when(demandRunRepository.findById(demandRunId))
                .thenReturn(Optional.of(demandRun));

        when(redistributionRunRepository.existsByDemandAnalysisRunId(demandRunId))
                .thenReturn(false);

        MedicineRedistributionRun persistedRun =
                MedicineRedistributionRun.create(demandRunId);

        ReflectionTestUtils.setField(
                persistedRun,
                "redistributionRunId",
                UUID.randomUUID()
        );

        when(redistributionRunRepository.saveAndFlush(
                any(MedicineRedistributionRun.class)
        )).thenReturn(persistedRun);

        when(resultRepository.findByRunId(demandRunId))
                .thenReturn(results);

        when(redistributionRunRepository.save(
                any(MedicineRedistributionRun.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        lenient().when(
                facilityRepository.existsByFacilityIdAndStatus(
                        any(UUID.class),
                        eq("ACTIVE")
                )
        ).thenReturn(true);
    }


    @Test
    void calculatesCorrectDonorSurplusAndRecipientShortage() {

        MedicineDemandAnalysisResult donor = result(
                UUID.randomUUID(),
                donorFacilityId,
                medicineId,
                1500L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_LOW
        );

        MedicineDemandAnalysisResult recipient = result(
                UUID.randomUUID(),
                recipientFacilityId,
                medicineId,
                200L,
                600,
                1000,
                MedicineDemandAnalysisResult.RISK_HIGH
        );

        prepareSuccessfulGeneration(List.of(donor, recipient));

        redistributionService.generateRecommendations(demandRunId);

        ArgumentCaptor<List<MedicineRedistributionRecommendation>>
                captor = ArgumentCaptor.forClass(List.class);

        verify(recommendationRepository).saveAll(captor.capture());

        List<MedicineRedistributionRecommendation> saved =
                captor.getValue();

        assertEquals(1, saved.size());

        MedicineRedistributionRecommendation recommendation =
                saved.get(0);

        assertEquals(500L, recommendation.getDonorSurplus());
        assertEquals(400L, recommendation.getRecipientShortage());
        assertEquals(400L, recommendation.getRecommendedQuantity());

        assertEquals(donorFacilityId,
                recommendation.getSourceFacilityId());

        assertEquals(recipientFacilityId,
                recommendation.getDestinationFacilityId());
    }

    @Test
    void recommendationQuantityUsesSmallerOfSurplusAndShortage() {

        MedicineDemandAnalysisResult donor = result(
                UUID.randomUUID(),
                donorFacilityId,
                medicineId,
                1800L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_LOW
        );

        MedicineDemandAnalysisResult recipient = result(
                UUID.randomUUID(),
                recipientFacilityId,
                medicineId,
                100L,
                300,
                800,
                MedicineDemandAnalysisResult.RISK_CRITICAL
        );

        prepareSuccessfulGeneration(List.of(donor, recipient));

        redistributionService.generateRecommendations(demandRunId);

        ArgumentCaptor<List<MedicineRedistributionRecommendation>>
                captor = ArgumentCaptor.forClass(List.class);

        verify(recommendationRepository).saveAll(captor.capture());

        assertEquals(
                200L,
                captor.getValue().get(0).getRecommendedQuantity()
        );
    }

    @Test
    void donorSurplusCannotBeAllocatedMoreThanOnce() {

        UUID firstRecipientId = UUID.randomUUID();
        UUID secondRecipientId = UUID.randomUUID();

        MedicineDemandAnalysisResult donor = result(
                UUID.randomUUID(),
                donorFacilityId,
                medicineId,
                1200L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_LOW
        );

        MedicineDemandAnalysisResult firstRecipient = result(
                UUID.randomUUID(),
                firstRecipientId,
                medicineId,
                100L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_CRITICAL
        );

        MedicineDemandAnalysisResult secondRecipient = result(
                UUID.randomUUID(),
                secondRecipientId,
                medicineId,
                100L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_HIGH
        );

        prepareSuccessfulGeneration(List.of(
                donor,
                firstRecipient,
                secondRecipient
        ));

        redistributionService.generateRecommendations(demandRunId);

        ArgumentCaptor<List<MedicineRedistributionRecommendation>>
                captor = ArgumentCaptor.forClass(List.class);

        verify(recommendationRepository).saveAll(captor.capture());

        List<MedicineRedistributionRecommendation> saved =
                captor.getValue();

        long totalAllocated = saved.stream()
                .mapToLong(
                        MedicineRedistributionRecommendation
                                ::getRecommendedQuantity
                )
                .sum();

        assertEquals(200L, totalAllocated);

        assertTrue(totalAllocated <= 200L);
    }

    @Test
    void criticalRecipientGetsPriorityOverHighRiskRecipient() {

        UUID criticalFacilityId = UUID.randomUUID();
        UUID highFacilityId = UUID.randomUUID();

        MedicineDemandAnalysisResult donor = result(
                UUID.randomUUID(),
                donorFacilityId,
                medicineId,
                1200L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_LOW
        );

        MedicineDemandAnalysisResult highRecipient = result(
                UUID.randomUUID(),
                highFacilityId,
                medicineId,
                100L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_HIGH
        );

        MedicineDemandAnalysisResult criticalRecipient = result(
                UUID.randomUUID(),
                criticalFacilityId,
                medicineId,
                100L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_CRITICAL
        );

        prepareSuccessfulGeneration(List.of(
                donor,
                highRecipient,
                criticalRecipient
        ));

        redistributionService.generateRecommendations(demandRunId);

        ArgumentCaptor<List<MedicineRedistributionRecommendation>>
                captor = ArgumentCaptor.forClass(List.class);

        verify(recommendationRepository).saveAll(captor.capture());

        List<MedicineRedistributionRecommendation> saved =
                captor.getValue();

        assertEquals(1, saved.size());

        assertEquals(
                criticalFacilityId,
                saved.get(0).getDestinationFacilityId()
        );
    }

    @Test
    void sameFacilityIsNeverRecommendedAsSourceAndDestination() {

        MedicineDemandAnalysisResult result = result(
                UUID.randomUUID(),
                donorFacilityId,
                medicineId,
                1500L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_LOW
        );

        prepareSuccessfulGeneration(List.of(result));

        MedicineRedistributionRun run =
                redistributionService.generateRecommendations(demandRunId);

        assertEquals(
                MedicineRedistributionRun.STATUS_SUCCESS,
                run.getStatus()
        );

        assertEquals(0, run.getRecommendationCount());

        verify(recommendationRepository, never()).saveAll(any());
    }

    @Test
    void unconfiguredStockSettingsAreExcluded() {

        MedicineDemandAnalysisResult donor = result(
                UUID.randomUUID(),
                donorFacilityId,
                medicineId,
                1500L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_LOW
        );

        MedicineDemandAnalysisResult recipient = result(
                UUID.randomUUID(),
                recipientFacilityId,
                medicineId,
                100L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_HIGH
        );

        when(recipient.getStockSettingsStatus()).thenReturn(
                MedicineDemandAnalysisResult.STOCK_SETTINGS_NOT_CONFIGURED
        );

        prepareSuccessfulGeneration(List.of(donor, recipient));

        MedicineRedistributionRun run =
                redistributionService.generateRecommendations(demandRunId);

        assertEquals(0, run.getRecommendationCount());

        verify(recommendationRepository, never()).saveAll(any());
    }

    @Test
    void inactiveRecipientFacilityIsExcluded() {

        MedicineDemandAnalysisResult donor = result(
                UUID.randomUUID(),
                donorFacilityId,
                medicineId,
                1500L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_LOW
        );

        MedicineDemandAnalysisResult recipient = result(
                UUID.randomUUID(),
                recipientFacilityId,
                medicineId,
                100L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_CRITICAL
        );

        prepareSuccessfulGeneration(List.of(donor, recipient));

        when(
                facilityRepository.existsByFacilityIdAndStatus(
                        recipientFacilityId,
                        "ACTIVE"
                )
        ).thenReturn(false);

        MedicineRedistributionRun run =
                redistributionService.generateRecommendations(demandRunId);

        assertEquals(0, run.getRecommendationCount());

        verify(recommendationRepository, never()).saveAll(any());
    }

    @Test
    void unsuccessfulDemandAnalysisRunIsRejected() {

        MedicineDemandAnalysisRun run = successfulDistrictRun();

        when(run.getStatus()).thenReturn(
                MedicineDemandAnalysisRun.STATUS_FAILED
        );

        when(demandRunRepository.findById(demandRunId))
                .thenReturn(Optional.of(run));

        assertThrows(
                IllegalStateException.class,
                () -> redistributionService.generateRecommendations(
                        demandRunId
                )
        );

        verifyNoInteractions(
                redistributionRunRepository,
                recommendationRepository
        );
    }


    @Test
    void hospitalSpecificDemandAnalysisRunIsRejected() {

        MedicineDemandAnalysisRun run = successfulDistrictRun();

        when(run.getRunType()).thenReturn(
                MedicineDemandAnalysisRun.RUN_TYPE_MANUAL_HOSPITAL
        );

        when(run.getFacilityId()).thenReturn(null);

        when(demandRunRepository.findById(demandRunId))
                .thenReturn(java.util.Optional.of(run));

        assertThrows(
                IllegalArgumentException.class,
                () -> redistributionService.generateRecommendations(
                        demandRunId
                )
        );

        verifyNoInteractions(
                redistributionRunRepository,
                recommendationRepository
        );
    }


    @Test
    void duplicateGenerationForSameDemandRunIsRejected() {

        MedicineDemandAnalysisRun demandRun = successfulDistrictRun();

        when(demandRunRepository.findById(demandRunId))
                .thenReturn(java.util.Optional.of(demandRun));

        when(redistributionRunRepository
                .existsByDemandAnalysisRunId(demandRunId))
                .thenReturn(true);

        assertThrows(
                IllegalStateException.class,
                () -> redistributionService.generateRecommendations(
                        demandRunId
                )
        );

        verify(redistributionRunRepository, never())
                .saveAndFlush(any());

        verifyNoInteractions(recommendationRepository);
    }

    @Test
    void noRecommendationsAreSavedWhenThereAreNoEligiblePairs() {

        MedicineDemandAnalysisResult result = result(
                UUID.randomUUID(),
                donorFacilityId,
                medicineId,
                400L,
                500,
                1000,
                MedicineDemandAnalysisResult.RISK_LOW
        );

        prepareSuccessfulGeneration(List.of(result));

        MedicineRedistributionRun run =
                redistributionService.generateRecommendations(demandRunId);

        assertEquals(0, run.getRecommendationCount());

        verify(recommendationRepository, never()).saveAll(any());
    }
}
