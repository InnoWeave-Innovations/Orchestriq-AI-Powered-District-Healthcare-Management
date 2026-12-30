
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.MedicineDemandAnalysisRunResponse;
import com.orchestriq.backend.dto.MedicineDemandAnalysisSummaryResponse;
import com.orchestriq.backend.entity.MedicineDemandAnalysisResult;
import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import com.orchestriq.backend.entity.MedicineDemandAnalysisSpike;
import com.orchestriq.backend.repository.MedicineDemandAnalysisResultRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisRunRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisSpikeRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MedicineDemandAnalysisSummaryService {

    private final MedicineDemandAnalysisRunRepository runRepository;
    private final MedicineDemandAnalysisResultRepository resultRepository;
    private final MedicineDemandAnalysisSpikeRepository spikeRepository;

    public MedicineDemandAnalysisSummaryService(
            MedicineDemandAnalysisRunRepository runRepository,
            MedicineDemandAnalysisResultRepository resultRepository,
            MedicineDemandAnalysisSpikeRepository spikeRepository
    ) {
        this.runRepository = runRepository;
        this.resultRepository = resultRepository;
        this.spikeRepository = spikeRepository;
    }

    @Transactional(readOnly = true)
    public MedicineDemandAnalysisSummaryResponse getSummary(
            UUID facilityScope
    ) {

        List<MedicineDemandAnalysisRun> successfulRuns =
                runRepository.findByStatusOrderByCreatedAtAsc(
                        MedicineDemandAnalysisRun.STATUS_SUCCESS
                );

        MedicineDemandAnalysisRun latestRun = successfulRuns.stream()
                .filter(run -> isVisibleRun(run, facilityScope))
                .max((first, second) ->
                        first.getCreatedAt().compareTo(second.getCreatedAt())
                )
                .orElse(null);

        if (latestRun == null) {
            return emptySummary();
        }

        List<MedicineDemandAnalysisResult> results =
                resultRepository.findByRunId(latestRun.getRunId());

        if (facilityScope != null) {
            results = results.stream()
                    .filter(result ->
                            facilityScope.equals(result.getFacilityId())
                    )
                    .toList();
        }

        Set<UUID> resultIds = results.stream()
                .map(MedicineDemandAnalysisResult::getResultId)
                .collect(Collectors.toSet());

        List<MedicineDemandAnalysisSpike> spikes =
                resultIds.isEmpty()
                        ? List.of()
                        : spikeRepository.findByResultIdIn(resultIds);

        Set<UUID> medicinesWithSpikes = results.stream()
                .filter(result ->
                        spikes.stream().anyMatch(spike ->
                                result.getResultId().equals(
                                        spike.getResultId()
                                )
                        )
                )
                .map(MedicineDemandAnalysisResult::getMedicineId)
                .collect(Collectors.toSet());

        long totalFacilities = results.stream()
                .map(MedicineDemandAnalysisResult::getFacilityId)
                .distinct()
                .count();

        return new MedicineDemandAnalysisSummaryResponse(

                latestRun.getRunId(),
                MedicineDemandAnalysisRunResponse.from(latestRun),

                totalFacilities,
                results.stream()
                        .map(MedicineDemandAnalysisResult::getMedicineId)
                        .distinct()
                        .count(),

                countRisk(results,
                        MedicineDemandAnalysisResult.RISK_CRITICAL),

                countRisk(results,
                        MedicineDemandAnalysisResult.RISK_HIGH),

                countRisk(results,
                        MedicineDemandAnalysisResult.RISK_MEDIUM),

                countRisk(results,
                        MedicineDemandAnalysisResult.RISK_LOW),

                countRisk(results,
                        MedicineDemandAnalysisResult.RISK_UNDETERMINED),

                results.stream()
                        .filter(result ->
                                MedicineDemandAnalysisResult
                                        .STATUS_INSUFFICIENT_DATA
                                        .equals(result.getAnalysisStatus())
                        )
                        .count(),

                results.stream()
                        .filter(MedicineDemandAnalysisResult::isZeroStockWarning)
                        .count(),

                spikes.size(),
                medicinesWithSpikes.size()
        );
    }

    private boolean isVisibleRun(
            MedicineDemandAnalysisRun run,
            UUID facilityScope
    ) {

        if (facilityScope == null) {
            // District summary uses district-wide analysis runs.
            return run.getFacilityId() == null;
        }

        if (facilityScope.equals(run.getFacilityId())) {
            return true;
        }

        // District-wide run is visible only when it has
        // results for the requesting facility.
        return run.getFacilityId() == null
                && resultRepository.existsByRunIdAndFacilityId(
                run.getRunId(),
                facilityScope
        );
    }

    private long countRisk(
            List<MedicineDemandAnalysisResult> results,
            String riskLevel
    ) {
        return results.stream()
                .filter(result ->
                        riskLevel.equals(result.getRiskLevel())
                )
                .count();
    }

    private MedicineDemandAnalysisSummaryResponse emptySummary() {

        return new MedicineDemandAnalysisSummaryResponse(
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
                0,
                0,
                0
        );
    }
}
