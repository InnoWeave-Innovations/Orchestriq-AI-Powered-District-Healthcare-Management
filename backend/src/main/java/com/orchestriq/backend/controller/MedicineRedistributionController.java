
package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.MedicineRedistributionRecommendationResponse;
import com.orchestriq.backend.dto.MedicineRedistributionRunResponse;
import com.orchestriq.backend.entity.MedicineRedistributionRun;
import com.orchestriq.backend.exception.ResourceNotFoundException;
import com.orchestriq.backend.repository.MedicineRedistributionRecommendationRepository;
import com.orchestriq.backend.repository.MedicineRedistributionRunRepository;
import com.orchestriq.backend.service.MedicineDemandAnalysisAccessService;
import com.orchestriq.backend.service.MedicineRedistributionService;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.orchestriq.backend.exception.ResourceConflictException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/redistribution")
public class MedicineRedistributionController {

    private final MedicineRedistributionService redistributionService;
    private final MedicineDemandAnalysisAccessService accessService;
    private final MedicineRedistributionRunRepository runRepository;
    private final MedicineRedistributionRecommendationRepository
            recommendationRepository;

    public MedicineRedistributionController(
            MedicineRedistributionService redistributionService,
            MedicineDemandAnalysisAccessService accessService,
            MedicineRedistributionRunRepository runRepository,
            MedicineRedistributionRecommendationRepository recommendationRepository
    ) {
        this.redistributionService = redistributionService;
        this.accessService = accessService;
        this.runRepository = runRepository;
        this.recommendationRepository = recommendationRepository;
    }

    // Only District Admin can generate district-wide recommendations.
    @PostMapping("/runs/{demandRunId}")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicineRedistributionRunResponse generateRecommendations(
            @PathVariable UUID demandRunId,
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        accessService.requireDistrictAdmin(userId);

        MedicineRedistributionRun run =
                redistributionService.generateRecommendations(demandRunId);

        return MedicineRedistributionRunResponse.from(run);
    }

    // District Admin sees all runs.
    // Hospital Admin and authorized Pharmacist see runs involving their facility.
    @GetMapping("/runs")
    public List<MedicineRedistributionRunResponse> getRuns(
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireDemandAnalysisViewer(userId);

        List<MedicineRedistributionRun> runs =
                runRepository.findAll(
                        Sort.by(Sort.Direction.DESC, "createdAt")
                );

        if (facilityScope != null) {
            runs = runs.stream()
                    .filter(run ->
                            recommendationRepository
                                    .existsByRunIdAndFacilityInvolved(
                                            run.getRedistributionRunId(),
                                            facilityScope
                                    )
                    )
                    .toList();
        }

        return runs.stream()
                .map(MedicineRedistributionRunResponse::from)
                .toList();
    }

    // Retrieve one redistribution run, subject to facility scope.
    @GetMapping("/runs/{runId}")
    public MedicineRedistributionRunResponse getRun(
            @PathVariable UUID runId,
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireDemandAnalysisViewer(userId);

        MedicineRedistributionRun run = findRun(runId);

        verifyFacilityScope(runId, facilityScope);

        return MedicineRedistributionRunResponse.from(run);
    }

    // Retrieve recommendations, filtered for the user's facility where applicable.
    @GetMapping("/runs/{runId}/recommendations")
    public List<MedicineRedistributionRecommendationResponse>
    getRecommendations(
            @PathVariable UUID runId,
            Authentication authentication
    ) {
        UUID userId = authenticatedUserId(authentication);

        UUID facilityScope =
                accessService.requireDemandAnalysisViewer(userId);

        MedicineRedistributionRun run = findRun(runId);

        verifyFacilityScope(runId, facilityScope);

        if (!MedicineRedistributionRun.STATUS_SUCCESS.equals(
                run.getStatus()
        )) {
            throw new ResourceConflictException(
                    "Recommendations are available only for successful runs."
            );
        }

        return recommendationRepository
                .findByRedistributionRunIdOrderByCreatedAtAsc(runId)
                .stream()
                .filter(recommendation ->
                        facilityScope == null
                                || facilityScope.equals(
                                recommendation.getSourceFacilityId()
                        )
                                || facilityScope.equals(
                                recommendation.getDestinationFacilityId()
                        )
                )
                .map(MedicineRedistributionRecommendationResponse::from)
                .toList();
    }

    private MedicineRedistributionRun findRun(UUID runId) {
        return runRepository.findById(runId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Redistribution run was not found."
                        )
                );
    }

    private void verifyFacilityScope(
            UUID runId,
            UUID facilityScope
    ) {
        if (facilityScope == null) {
            return;
        }

        boolean facilityInvolved =
                recommendationRepository.existsByRunIdAndFacilityInvolved(
                        runId,
                        facilityScope
                );

        if (!facilityInvolved) {
            throw new AccessDeniedException(
                    "You are not authorized to access this redistribution run."
            );
        }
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
}
