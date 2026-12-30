
package com.orchestriq.backend.controller;

import com.orchestriq.backend.entity.MedicineDemandAnalysisResult;
import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import com.orchestriq.backend.entity.MedicineDemandAnalysisSpike;

import com.orchestriq.backend.repository.MedicineDemandAnalysisResultRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisRunRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisSpikeRepository;

import com.orchestriq.backend.service.MedicineAvailabilityService;
import com.orchestriq.backend.service.MedicineDemandAnalysisAccessService;
import com.orchestriq.backend.service.MedicineDemandAnalysisOrchestrationService;
import com.orchestriq.backend.service.MedicineDemandAnalysisSummaryService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineDemandAnalysisControllerTest {

    @Mock
    private MedicineDemandAnalysisOrchestrationService orchestrationService;

    @Mock
    private MedicineDemandAnalysisAccessService accessService;

    @Mock
    private MedicineDemandAnalysisRunRepository runRepository;

    @Mock
    private MedicineDemandAnalysisResultRepository resultRepository;

    @Mock
    private MedicineDemandAnalysisSpikeRepository spikeRepository;

    @Mock
    private MedicineAvailabilityService availabilityService;

    @Mock
    private MedicineDemandAnalysisSummaryService summaryService;

    @InjectMocks
    private MedicineDemandAnalysisController controller;

    private UUID districtAdminId;
    private UUID hospitalAdminId;
    private UUID facilityId;
    private UUID anotherFacilityId;

    @BeforeEach
    void setUp() {
        districtAdminId = UUID.randomUUID();
        hospitalAdminId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
        anotherFacilityId = UUID.randomUUID();
    }

    private UsernamePasswordAuthenticationToken authentication(UUID userId) {
        return new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                List.of()
        );
    }

    private MedicineDemandAnalysisRun successfulDistrictRun(UUID runId) {
        MedicineDemandAnalysisRun run =
                mock(MedicineDemandAnalysisRun.class);

        lenient().when(run.getRunId()).thenReturn(runId);
        lenient().when(run.getFacilityId()).thenReturn(null);
        lenient().when(run.getStatus()).thenReturn(
                MedicineDemandAnalysisRun.STATUS_SUCCESS
        );

        return run;
    }

    @Test
    void districtAdminCanListAllAnalysisRuns() {

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt")
        )).thenReturn(List.of());

        var response = controller.getRuns(
                authentication(districtAdminId)
        );

        assertNotNull(response);
        assertTrue(response.isEmpty());

        verify(runRepository).findAll(
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        verify(runRepository, never())
                .findByFacilityIdIsNullOrFacilityIdOrderByCreatedAtDesc(
                        any(UUID.class)
                );
    }

    @Test
    void hospitalUserUsesFacilityScopedRunListing() {

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        MedicineDemandAnalysisRun districtRun =
                mock(MedicineDemandAnalysisRun.class);

        when(districtRun.getFacilityId()).thenReturn(null);

        UUID runId = UUID.randomUUID();

        when(districtRun.getRunId()).thenReturn(runId);

        when(runRepository
                .findByFacilityIdIsNullOrFacilityIdOrderByCreatedAtDesc(
                        facilityId
                ))
                .thenReturn(List.of(districtRun));

        when(resultRepository.existsByRunIdAndFacilityId(
                runId,
                facilityId
        )).thenReturn(false);

        var response = controller.getRuns(
                authentication(hospitalAdminId)
        );

        assertNotNull(response);
        assertTrue(response.isEmpty());

        verify(runRepository)
                .findByFacilityIdIsNullOrFacilityIdOrderByCreatedAtDesc(
                        facilityId
                );

        verify(resultRepository)
                .existsByRunIdAndFacilityId(runId, facilityId);

        verify(runRepository, never()).findAll(any(Sort.class));
    }

    @Test
    void hospitalUserCannotAccessAnotherFacilitiesDistrictRun() {

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        UUID runId = UUID.randomUUID();

        MedicineDemandAnalysisRun run =
                mock(MedicineDemandAnalysisRun.class);

        when(run.getRunId()).thenReturn(runId);
        when(run.getFacilityId()).thenReturn(null);

        when(runRepository.findById(runId))
                .thenReturn(Optional.of(run));

        when(resultRepository.existsByRunIdAndFacilityId(
                runId,
                facilityId
        )).thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getRun(
                        runId,
                        authentication(hospitalAdminId)
                )
        );

        verify(resultRepository)
                .existsByRunIdAndFacilityId(runId, facilityId);
    }

    @Test
    void doctorCannotViewDemandAnalysisRuns() {

        UUID doctorId = UUID.randomUUID();

        when(accessService.requireDemandAnalysisViewer(doctorId))
                .thenThrow(new AccessDeniedException(
                        "You are not authorized to view demand analysis."
                ));

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getRuns(authentication(doctorId))
        );

        verifyNoInteractions(runRepository);
    }

    @Test
    void districtAdminCanViewDistrictSpikeEvents() {

        UUID runId = UUID.randomUUID();
        UUID resultId = UUID.randomUUID();
        UUID medicineId = UUID.randomUUID();

        MedicineDemandAnalysisRun run = successfulDistrictRun(runId);

        MedicineDemandAnalysisResult result =
                mock(MedicineDemandAnalysisResult.class);

        when(result.getResultId()).thenReturn(resultId);
        when(result.getFacilityId()).thenReturn(facilityId);
        when(result.getMedicineId()).thenReturn(medicineId);

        MedicineDemandAnalysisSpike spike =
                mock(MedicineDemandAnalysisSpike.class);

        when(spike.getResultId()).thenReturn(resultId);

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findById(runId))
                .thenReturn(Optional.of(run));

        when(resultRepository.findByRunId(runId))
                .thenReturn(List.of(result));

        when(spikeRepository.findByResultIdIn(List.of(resultId)))
                .thenReturn(List.of(spike));

        var response = controller.getSpikes(
                runId,
                authentication(districtAdminId)
        );

        assertEquals(1, response.size());
        assertEquals(resultId, response.get(0).resultId());
        assertEquals(facilityId, response.get(0).facilityId());
        assertEquals(medicineId, response.get(0).medicineId());

        verify(spikeRepository).findByResultIdIn(List.of(resultId));
    }

    @Test
    void hospitalUserOnlyReceivesOwnFacilitySpikeEvents() {

        UUID runId = UUID.randomUUID();

        UUID ownResultId = UUID.randomUUID();
        UUID otherResultId = UUID.randomUUID();

        UUID ownMedicineId = UUID.randomUUID();

        MedicineDemandAnalysisRun run = successfulDistrictRun(runId);

        MedicineDemandAnalysisResult ownResult =
                mock(MedicineDemandAnalysisResult.class);

        when(ownResult.getResultId()).thenReturn(ownResultId);
        when(ownResult.getFacilityId()).thenReturn(facilityId);
        when(ownResult.getMedicineId()).thenReturn(ownMedicineId);

        MedicineDemandAnalysisResult otherResult =
                mock(MedicineDemandAnalysisResult.class);

        when(otherResult.getFacilityId()).thenReturn(anotherFacilityId);

        MedicineDemandAnalysisSpike ownSpike =
                mock(MedicineDemandAnalysisSpike.class);

        when(ownSpike.getResultId()).thenReturn(ownResultId);

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        when(runRepository.findById(runId))
                .thenReturn(Optional.of(run));

        when(resultRepository.existsByRunIdAndFacilityId(
                runId,
                facilityId
        )).thenReturn(true);

        when(resultRepository.findByRunId(runId))
                .thenReturn(List.of(ownResult, otherResult));

        when(spikeRepository.findByResultIdIn(
                List.of(ownResultId)
        )).thenReturn(List.of(ownSpike));

        var response = controller.getSpikes(
                runId,
                authentication(hospitalAdminId)
        );

        assertEquals(1, response.size());
        assertEquals(ownResultId, response.get(0).resultId());
        assertEquals(facilityId, response.get(0).facilityId());
        assertEquals(ownMedicineId, response.get(0).medicineId());

        verify(spikeRepository)
                .findByResultIdIn(List.of(ownResultId));

        verify(spikeRepository, never())
                .findByResultIdIn(List.of(otherResultId));
    }

    @Test
    void unsuccessfulRunCannotExposeSpikeEvents() {

        UUID runId = UUID.randomUUID();

        MedicineDemandAnalysisRun run =
                mock(MedicineDemandAnalysisRun.class);

        when(run.getStatus()).thenReturn(
                MedicineDemandAnalysisRun.STATUS_RUNNING
        );

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findById(runId))
                .thenReturn(Optional.of(run));

        assertThrows(
                IllegalStateException.class,
                () -> controller.getSpikes(
                        runId,
                        authentication(districtAdminId)
                )
        );

        verifyNoInteractions(spikeRepository);
        verify(resultRepository, never()).findByRunId(runId);
    }

    @Test
    void hospitalUserCannotViewUnauthorizedRunSpikes() {

        UUID runId = UUID.randomUUID();

        MedicineDemandAnalysisRun run =
                mock(MedicineDemandAnalysisRun.class);

        when(run.getRunId()).thenReturn(runId);
        when(run.getFacilityId()).thenReturn(null);

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        when(runRepository.findById(runId))
                .thenReturn(Optional.of(run));

        when(resultRepository.existsByRunIdAndFacilityId(
                runId,
                facilityId
        )).thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getSpikes(
                        runId,
                        authentication(hospitalAdminId)
                )
        );

        verifyNoInteractions(spikeRepository);
        verify(resultRepository, never()).findByRunId(runId);
    }

    @Test
    void unknownRunCannotExposeSpikeEvents() {

        UUID runId = UUID.randomUUID();

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findById(runId))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> controller.getSpikes(
                        runId,
                        authentication(districtAdminId)
                )
        );

        verifyNoInteractions(resultRepository, spikeRepository);
    }
}
