
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.MedicineAvailabilityResponse;
import com.orchestriq.backend.dto.MedicineDemandAnalysisResultResponse;
import com.orchestriq.backend.dto.MedicineDemandAnalysisRunResponse;
import com.orchestriq.backend.dto.MedicineDemandAnalysisSpikeResponse;
import com.orchestriq.backend.dto.MedicineDemandAnalysisSummaryResponse;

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

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/demand-analysis")
public class MedicineDemandAnalysisController {

    private final MedicineDemandAnalysisOrchestrationService orchestrationService;
    private final MedicineDemandAnalysisAccessService accessService;
    private final MedicineDemandAnalysisRunRepository runRepository;
    private final MedicineDemandAnalysisResultRepository resultRepository;
    private final MedicineDemandAnalysisSpikeRepository spikeRepository;
    private final MedicineAvailabilityService availabilityService;
    private final MedicineDemandAnalysisSummaryService summaryService;

    public MedicineDemandAnalysisController(
            MedicineDemandAnalysisOrchestrationService orchestrationService,
            MedicineDemandAnalysisAccessService accessService,
            MedicineDemandAnalysisRunRepository runRepository,
            MedicineDemandAnalysisResultRepository resultRepository,
            MedicineDemandAnalysisSpikeRepository spikeRepository,
            MedicineAvailabilityService availabilityService,
            MedicineDemandAnalysisSummaryService summaryService
    ) {
        this.orchestrationService = orchestrationService;
        this.accessService = accessService;
        this.runRepository = runRepository;
        this.resultRepository = resultRepository;
        this.spikeRepository = spikeRepository;
        this.availabilityService = availabilityService;
        this.summaryService = summaryService;
    }

    @PostMapping("/runs/manual/district")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicineDemandAnalysisRunResponse executeDistrictRun(
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);
        UUID requestedBy = accessService.requireDistrictAdmin(userId);

        UUID runId = orchestrationService.executeManualRun(requestedBy);

        return getRunResponse(runId);
    }

    @PostMapping("/runs/manual/hospital")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicineDemandAnalysisRunResponse executeHospitalRun(
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);
        UUID facilityId = accessService.requireHospitalAdmin(userId);

        UUID runId = orchestrationService.executeManualHospitalRun(
                userId,
                facilityId
        );

        return getRunResponse(runId);
    }

    @GetMapping("/runs")
    public List<MedicineDemandAnalysisRunResponse> getRuns(
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireDemandAnalysisViewer(userId);

        List<MedicineDemandAnalysisRun> runs;

        if (facilityScope == null) {
            runs = runRepository.findAll(
                    Sort.by(Sort.Direction.DESC, "createdAt")
            );
        } else {
            runs = runRepository
                    .findByFacilityIdIsNullOrFacilityIdOrderByCreatedAtDesc(
                            facilityScope
                    )
                    .stream()
                    .filter(run ->
                            facilityScope.equals(run.getFacilityId())
                                    || resultRepository.existsByRunIdAndFacilityId(
                                    run.getRunId(),
                                    facilityScope
                            )
                    )
                    .toList();
        }

        return runs.stream()
                .map(MedicineDemandAnalysisRunResponse::from)
                .toList();
    }

    @GetMapping("/summary")
    public MedicineDemandAnalysisSummaryResponse getSummary(
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireDemandAnalysisViewer(userId);

        return summaryService.getSummary(facilityScope);
    }

    @GetMapping("/runs/{runId}")
    public MedicineDemandAnalysisRunResponse getRun(
            @PathVariable UUID runId,
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireDemandAnalysisViewer(userId);

        MedicineDemandAnalysisRun run = findRun(runId);

        verifyRunScope(run, facilityScope);

        return MedicineDemandAnalysisRunResponse.from(run);
    }

    @GetMapping("/runs/{runId}/results")
    public List<MedicineDemandAnalysisResultResponse> getResults(
            @PathVariable UUID runId,
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireDemandAnalysisViewer(userId);

        MedicineDemandAnalysisRun run = findRun(runId);

        verifyRunScope(run, facilityScope);

        verifySuccessfulRun(run);

        List<MedicineDemandAnalysisResult> results =
                resultRepository.findByRunId(runId);

        if (facilityScope != null) {
            results = results.stream()
                    .filter(result ->
                            facilityScope.equals(result.getFacilityId())
                    )
                    .toList();
        }

        return results.stream()
                .map(MedicineDemandAnalysisResultResponse::from)
                .toList();
    }

    @GetMapping("/runs/{runId}/spikes")
    public List<MedicineDemandAnalysisSpikeResponse> getSpikes(
            @PathVariable UUID runId,
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireDemandAnalysisViewer(userId);

        MedicineDemandAnalysisRun run = findRun(runId);

        verifyRunScope(run, facilityScope);

        verifySuccessfulRun(run);

        List<MedicineDemandAnalysisResult> results =
                resultRepository.findByRunId(runId);

        if (facilityScope != null) {
            results = results.stream()
                    .filter(result ->
                            facilityScope.equals(result.getFacilityId())
                    )
                    .toList();
        }

        if (results.isEmpty()) {
            return List.of();
        }

        Map<UUID, MedicineDemandAnalysisResult> resultById =
                results.stream()
                        .collect(Collectors.toMap(
                                MedicineDemandAnalysisResult::getResultId,
                                Function.identity()
                        ));

        List<UUID> resultIds = results.stream()
                .map(MedicineDemandAnalysisResult::getResultId)
                .toList();

        List<MedicineDemandAnalysisSpike> spikes =
                spikeRepository.findByResultIdIn(resultIds);

        return spikes.stream()
                .filter(spike ->
                        resultById.containsKey(spike.getResultId())
                )
                .map(spike -> {
                    MedicineDemandAnalysisResult result =
                            resultById.get(spike.getResultId());

                    return MedicineDemandAnalysisSpikeResponse.from(
                            spike,
                            result.getFacilityId(),
                            result.getMedicineId()
                    );
                })
                .toList();
    }

    private MedicineDemandAnalysisRun findRun(UUID runId) {
        return runRepository.findById(runId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Analysis run not found."
                        )
                );
    }

    private void verifyRunScope(
            MedicineDemandAnalysisRun run,
            UUID facilityScope
    ) {
        if (facilityScope == null) {
            return;
        }

        if (facilityScope.equals(run.getFacilityId())) {
            return;
        }

        if (run.getFacilityId() == null
                && resultRepository.existsByRunIdAndFacilityId(
                run.getRunId(),
                facilityScope
        )) {
            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to access this analysis run."
        );
    }

    private void verifySuccessfulRun(MedicineDemandAnalysisRun run) {
        if (!MedicineDemandAnalysisRun.STATUS_SUCCESS.equals(
                run.getStatus()
        )) {
            throw new IllegalStateException(
                    "Results are available only for successful runs."
            );
        }
    }

    private MedicineDemandAnalysisRunResponse getRunResponse(UUID runId) {
        MedicineDemandAnalysisRun run = findRun(runId);

        return MedicineDemandAnalysisRunResponse.from(run);
    }

    private UUID authenticatedUserId(Authentication authentication) {
        if (authentication == null
                || authentication.getPrincipal() == null
                || !authentication.isAuthenticated()) {
            throw new AccessDeniedException(
                    "Authentication is required."
            );
        }

        try {
            return UUID.fromString(
                    authentication.getPrincipal().toString()
            );
        } catch (IllegalArgumentException exception) {
            throw new AccessDeniedException(
                    "Invalid authenticated user identifier."
            );
        }
    }

    @GetMapping("/availability/{facilityId}")
    public List<MedicineAvailabilityResponse> getDoctorAvailability(
            @PathVariable UUID facilityId,
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        return availabilityService.getDoctorAvailability(
                userId,
                facilityId
        );
    }
}
