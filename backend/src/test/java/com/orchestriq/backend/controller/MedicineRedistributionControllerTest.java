
package com.orchestriq.backend.controller;

import com.orchestriq.backend.entity.MedicineRedistributionRecommendation;
import com.orchestriq.backend.entity.MedicineRedistributionRun;
import com.orchestriq.backend.repository.MedicineRedistributionRecommendationRepository;
import com.orchestriq.backend.repository.MedicineRedistributionRunRepository;
import com.orchestriq.backend.service.MedicineDemandAnalysisAccessService;
import com.orchestriq.backend.service.MedicineRedistributionService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.orchestriq.backend.exception.ResourceConflictException;

@ExtendWith(MockitoExtension.class)
class MedicineRedistributionControllerTest {

    @Mock
    private MedicineRedistributionService redistributionService;

    @Mock
    private MedicineDemandAnalysisAccessService accessService;

    @Mock
    private MedicineRedistributionRunRepository runRepository;

    @Mock
    private MedicineRedistributionRecommendationRepository
            recommendationRepository;

    @InjectMocks
    private MedicineRedistributionController controller;

    private UUID districtAdminId;
    private UUID hospitalAdminId;
    private UUID facilityId;
    private UUID anotherFacilityId;
    private UUID demandRunId;
    private UUID redistributionRunId;

    @BeforeEach
    void setUp() {
        districtAdminId = UUID.randomUUID();
        hospitalAdminId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
        anotherFacilityId = UUID.randomUUID();
        demandRunId = UUID.randomUUID();
        redistributionRunId = UUID.randomUUID();
    }

    private UsernamePasswordAuthenticationToken authentication(
            UUID userId
    ) {
        return new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                List.of()
        );
    }

    private MedicineRedistributionRun successfulRun(UUID runId) {

        MedicineRedistributionRun run =
                mock(MedicineRedistributionRun.class);

        lenient().when(run.getRedistributionRunId()).thenReturn(runId);
        lenient().when(run.getDemandAnalysisRunId()).thenReturn(demandRunId);
        lenient().when(run.getStatus()).thenReturn(
                MedicineRedistributionRun.STATUS_SUCCESS
        );
        lenient().when(run.getRecommendationCount()).thenReturn(1);

        return run;
    }

    private MedicineRedistributionRecommendation recommendation(
            UUID sourceFacilityId,
            UUID destinationFacilityId
    ) {

        MedicineRedistributionRecommendation recommendation =
                mock(MedicineRedistributionRecommendation.class);

        lenient().when(recommendation.getRecommendationId())
                .thenReturn(UUID.randomUUID());

        lenient().when(recommendation.getRedistributionRunId())
                .thenReturn(redistributionRunId);

        lenient().when(recommendation.getMedicineId())
                .thenReturn(UUID.randomUUID());

        lenient().when(recommendation.getSourceFacilityId())
                .thenReturn(sourceFacilityId);

        lenient().when(recommendation.getDestinationFacilityId())
                .thenReturn(destinationFacilityId);

        lenient().when(recommendation.getDonorSurplus())
                .thenReturn(500L);

        lenient().when(recommendation.getRecipientShortage())
                .thenReturn(400L);

        lenient().when(recommendation.getRecommendedQuantity())
                .thenReturn(400L);

        lenient().when(recommendation.getDonorUsableStock())
                .thenReturn(1500L);

        lenient().when(recommendation.getRecipientUsableStock())
                .thenReturn(100L);

        lenient().when(recommendation.getDonorMaximumStockLevel())
                .thenReturn(1000);

        lenient().when(recommendation.getRecipientReorderLevel())
                .thenReturn(500);

        return recommendation;
    }

    @Test
    void districtAdminCanGenerateRedistributionRecommendations() {

        MedicineRedistributionRun run =
                successfulRun(redistributionRunId);

        when(accessService.requireDistrictAdmin(districtAdminId))
                .thenReturn(districtAdminId);

        when(redistributionService.generateRecommendations(demandRunId))
                .thenReturn(run);

        var response = controller.generateRecommendations(
                demandRunId,
                authentication(districtAdminId)
        );

        assertNotNull(response);
        assertEquals(redistributionRunId, response.redistributionRunId());
        assertEquals(demandRunId, response.demandAnalysisRunId());
        assertEquals(
                MedicineRedistributionRun.STATUS_SUCCESS,
                response.status()
        );

        verify(accessService).requireDistrictAdmin(districtAdminId);
        verify(redistributionService).generateRecommendations(demandRunId);
    }

    @Test
    void nonDistrictAdminCannotGenerateRecommendations() {

        when(accessService.requireDistrictAdmin(hospitalAdminId))
                .thenThrow(new AccessDeniedException(
                        "Only District Admin can perform this operation."
                ));

        assertThrows(
                AccessDeniedException.class,
                () -> controller.generateRecommendations(
                        demandRunId,
                        authentication(hospitalAdminId)
                )
        );

        verify(redistributionService, never())
                .generateRecommendations(any(UUID.class));
    }

    @Test
    void districtAdminCanListAllRedistributionRuns() {

        MedicineRedistributionRun run =
                successfulRun(redistributionRunId);

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findAll(
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC,
                        "createdAt"
                )
        )).thenReturn(List.of(run));

        var response = controller.getRuns(
                authentication(districtAdminId)
        );

        assertEquals(1, response.size());
        assertEquals(redistributionRunId,
                response.get(0).redistributionRunId());

        verify(runRepository).findAll(any(
                org.springframework.data.domain.Sort.class
        ));
    }

    @Test
    void hospitalAdminCanOnlyListRunsInvolvingTheirFacility() {

        MedicineRedistributionRun involvedRun =
                successfulRun(redistributionRunId);

        UUID unrelatedRunId = UUID.randomUUID();

        MedicineRedistributionRun unrelatedRun =
                successfulRun(unrelatedRunId);

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        when(runRepository.findAll(
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC,
                        "createdAt"
                )
        )).thenReturn(List.of(involvedRun, unrelatedRun));

        when(recommendationRepository.existsByRunIdAndFacilityInvolved(
                redistributionRunId,
                facilityId
        )).thenReturn(true);

        when(recommendationRepository.existsByRunIdAndFacilityInvolved(
                unrelatedRunId,
                facilityId
        )).thenReturn(false);

        var response = controller.getRuns(
                authentication(hospitalAdminId)
        );

        assertEquals(1, response.size());
        assertEquals(redistributionRunId,
                response.get(0).redistributionRunId());
    }

    @Test
    void hospitalAdminCannotAccessRunWithoutFacilityInvolvement() {

        MedicineRedistributionRun run =
                successfulRun(redistributionRunId);

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        when(runRepository.findById(redistributionRunId))
                .thenReturn(Optional.of(run));

        when(recommendationRepository.existsByRunIdAndFacilityInvolved(
                redistributionRunId,
                facilityId
        )).thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getRun(
                        redistributionRunId,
                        authentication(hospitalAdminId)
                )
        );
    }

    @Test
    void hospitalAdminOnlyReceivesRecommendationsInvolvingTheirFacility() {

        MedicineRedistributionRun run =
                successfulRun(redistributionRunId);

        MedicineRedistributionRecommendation involvedRecommendation =
                recommendation(facilityId, anotherFacilityId);

        MedicineRedistributionRecommendation unrelatedRecommendation =
                recommendation(
                        UUID.randomUUID(),
                        UUID.randomUUID()
                );

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        when(runRepository.findById(redistributionRunId))
                .thenReturn(Optional.of(run));

        when(recommendationRepository.existsByRunIdAndFacilityInvolved(
                redistributionRunId,
                facilityId
        )).thenReturn(true);

        when(recommendationRepository
                .findByRedistributionRunIdOrderByCreatedAtAsc(
                        redistributionRunId
                )).thenReturn(List.of(
                involvedRecommendation,
                unrelatedRecommendation
        ));

        var response = controller.getRecommendations(
                redistributionRunId,
                authentication(hospitalAdminId)
        );

        assertEquals(1, response.size());

        assertEquals(
                facilityId,
                response.get(0).sourceFacilityId()
        );
    }

    @Test
    void recommendationsCannotBeRetrievedForUnsuccessfulRun() {

        MedicineRedistributionRun run =
                mock(MedicineRedistributionRun.class);

        when(run.getStatus()).thenReturn(
                MedicineRedistributionRun.STATUS_FAILED
        );

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findById(redistributionRunId))
                .thenReturn(Optional.of(run));

        assertThrows(
                ResourceConflictException.class,
                () -> controller.getRecommendations(
                        redistributionRunId,
                        authentication(districtAdminId)
                )
        );

        verify(recommendationRepository, never())
                .findByRedistributionRunIdOrderByCreatedAtAsc(
                        any(UUID.class)
                );
    }

    @Test
    void missingRedistributionRunIsRejected() {

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findById(redistributionRunId))
                .thenReturn(Optional.empty());

        assertThrows(
                RuntimeException.class,
                () -> controller.getRun(
                        redistributionRunId,
                        authentication(districtAdminId)
                )
        );
    }

    @Test
    void unauthenticatedRequestIsRejected() {

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getRuns(null)
        );

        verifyNoInteractions(
                accessService,
                runRepository
        );
    }
}
