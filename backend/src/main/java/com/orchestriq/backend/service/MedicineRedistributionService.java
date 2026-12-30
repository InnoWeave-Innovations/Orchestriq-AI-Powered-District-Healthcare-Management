package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineDemandAnalysisResult;
import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import com.orchestriq.backend.entity.MedicineRedistributionRecommendation;
import com.orchestriq.backend.entity.MedicineRedistributionRun;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisResultRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisRunRepository;
import com.orchestriq.backend.repository.MedicineRedistributionRecommendationRepository;
import com.orchestriq.backend.repository.MedicineRedistributionRunRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MedicineRedistributionService {

    private static final String FACILITY_STATUS_ACTIVE = "ACTIVE";

    private final MedicineDemandAnalysisRunRepository demandRunRepository;
    private final MedicineDemandAnalysisResultRepository resultRepository;
    private final MedicineRedistributionRunRepository redistributionRunRepository;
    private final MedicineRedistributionRecommendationRepository recommendationRepository;
    private final HealthcareFacilityRepository facilityRepository;

    public MedicineRedistributionService(
            MedicineDemandAnalysisRunRepository demandRunRepository,
            MedicineDemandAnalysisResultRepository resultRepository,
            MedicineRedistributionRunRepository redistributionRunRepository,
            MedicineRedistributionRecommendationRepository recommendationRepository,
            HealthcareFacilityRepository facilityRepository
    ) {
        this.demandRunRepository = demandRunRepository;
        this.resultRepository = resultRepository;
        this.redistributionRunRepository = redistributionRunRepository;
        this.recommendationRepository = recommendationRepository;
        this.facilityRepository = facilityRepository;
    }

    /**
     * Generates recommendations from one successful district-wide
     * demand-analysis run.
     *
     * This operation does not modify actual inventory.
     */
    @Transactional
    public MedicineRedistributionRun generateRecommendations(
            UUID demandAnalysisRunId
    ) {

        if (demandAnalysisRunId == null) {
            throw new IllegalArgumentException(
                    "Demand analysis run ID is required."
            );
        }

        MedicineDemandAnalysisRun demandRun =
                demandRunRepository.findById(demandAnalysisRunId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Demand analysis run was not found."
                        ));

        validateDemandAnalysisRun(demandRun);

        if (redistributionRunRepository
                .existsByDemandAnalysisRunId(demandAnalysisRunId)) {
            throw new IllegalStateException(
                    "Redistribution recommendations have already "
                            + "been generated for this demand-analysis run."
            );
        }

        MedicineRedistributionRun redistributionRun =
                MedicineRedistributionRun.create(demandAnalysisRunId);

        try {
            redistributionRun =
                    redistributionRunRepository.saveAndFlush(
                            redistributionRun
                    );
        } catch (DataIntegrityViolationException exception) {
            throw new IllegalStateException(
                    "A redistribution run already exists for this "
                            + "demand-analysis run.",
                    exception
            );
        }

        List<MedicineDemandAnalysisResult> results =
                resultRepository.findByRunId(demandAnalysisRunId);

        List<MedicineRedistributionRecommendation> recommendations =
                calculateRecommendations(
                        redistributionRun.getRedistributionRunId(),
                        results
                );

        if (!recommendations.isEmpty()) {
            recommendationRepository.saveAll(recommendations);
            recommendationRepository.flush();
        }

        redistributionRun.markSuccess(recommendations.size());

        return redistributionRunRepository.save(redistributionRun);
    }

    private void validateDemandAnalysisRun(
            MedicineDemandAnalysisRun run
    ) {

        if (!MedicineDemandAnalysisRun.STATUS_SUCCESS.equals(
                run.getStatus()
        )) {
            throw new IllegalStateException(
                    "Redistribution requires a successful "
                            + "demand-analysis run."
            );
        }

        boolean districtWideRun =
                run.getFacilityId() == null
                        && (
                        MedicineDemandAnalysisRun.RUN_TYPE_SCHEDULED
                                .equals(run.getRunType())
                                || MedicineDemandAnalysisRun.RUN_TYPE_MANUAL_DISTRICT
                                .equals(run.getRunType())
                );

        if (!districtWideRun) {
            throw new IllegalArgumentException(
                    "Only successful district-wide demand-analysis "
                            + "runs can generate redistribution recommendations."
            );
        }
    }

    private List<MedicineRedistributionRecommendation>
    calculateRecommendations(
            UUID redistributionRunId,
            List<MedicineDemandAnalysisResult> results
    ) {

        if (results == null || results.isEmpty()) {
            return new ArrayList<>();
        }

        Map<UUID, List<MedicineDemandAnalysisResult>> resultsByMedicine =
                new HashMap<>();

        for (MedicineDemandAnalysisResult result : results) {

            if (result == null
                    || result.getMedicineId() == null
                    || result.getFacilityId() == null) {
                continue;
            }

            resultsByMedicine
                    .computeIfAbsent(
                            result.getMedicineId(),
                            ignored -> new ArrayList<>()
                    )
                    .add(result);
        }

        List<MedicineRedistributionRecommendation> recommendations =
                new ArrayList<>();

        for (List<MedicineDemandAnalysisResult> medicineResults
                : resultsByMedicine.values()) {

            List<MedicineDemandAnalysisResult> donors =
                    medicineResults.stream()
                            .filter(this::isEligibleDonor)
                            .sorted(Comparator.comparing(
                                    MedicineDemandAnalysisResult::getFacilityId
                            ))
                            .toList();

            List<MedicineDemandAnalysisResult> recipients =
                    medicineResults.stream()
                            .filter(this::isEligibleRecipient)
                            .sorted(
                                    Comparator
                                            .comparingInt(this::getRiskPriority)
                                            .thenComparing(
                                                    MedicineDemandAnalysisResult::getFacilityId
                                            )
                            )
                            .toList();

            Map<UUID, Long> remainingDonorSurplus = new HashMap<>();
            Map<UUID, Long> remainingRecipientShortage = new HashMap<>();

            for (MedicineDemandAnalysisResult donor : donors) {

                long surplus =
                        donor.getUsableStock()
                                - donor.getMaximumStockLevel();

                remainingDonorSurplus.put(
                        donor.getFacilityId(),
                        surplus
                );
            }

            for (MedicineDemandAnalysisResult recipient : recipients) {

                long shortage =
                        recipient.getReorderLevel()
                                - recipient.getUsableStock();

                remainingRecipientShortage.put(
                        recipient.getFacilityId(),
                        shortage
                );
            }

            for (MedicineDemandAnalysisResult donor : donors) {

                long donorRemaining =
                        remainingDonorSurplus.get(donor.getFacilityId());

                if (donorRemaining <= 0) {
                    continue;
                }

                for (MedicineDemandAnalysisResult recipient : recipients) {

                    if (donor.getFacilityId().equals(
                            recipient.getFacilityId()
                    )) {
                        continue;
                    }

                    long recipientRemaining =
                            remainingRecipientShortage.get(
                                    recipient.getFacilityId()
                            );

                    if (recipientRemaining <= 0) {
                        continue;
                    }

                    long recommendedQuantity =
                            Math.min(
                                    donorRemaining,
                                    recipientRemaining
                            );

                    if (recommendedQuantity <= 0) {
                        continue;
                    }

                    recommendations.add(
                            MedicineRedistributionRecommendation.create(
                                    redistributionRunId,
                                    donor,
                                    recipient,
                                    donorRemaining,
                                    recipientRemaining,
                                    recommendedQuantity
                            )
                    );

                    donorRemaining -= recommendedQuantity;
                    recipientRemaining -= recommendedQuantity;

                    remainingDonorSurplus.put(
                            donor.getFacilityId(),
                            donorRemaining
                    );

                    remainingRecipientShortage.put(
                            recipient.getFacilityId(),
                            recipientRemaining
                    );

                    if (donorRemaining == 0) {
                        break;
                    }
                }
            }
        }

        return recommendations;
    }

    private boolean isEligibleDonor(
            MedicineDemandAnalysisResult result
    ) {

        return isAnalysisUsable(result)

                && isActiveFacility(result.getFacilityId())

                && MedicineDemandAnalysisResult.STOCK_SETTINGS_CONFIGURED
                .equals(result.getStockSettingsStatus())

                && result.getMaximumStockLevel() != null

                && result.getUsableStock() != null

                && result.getUsableStock()
                > result.getMaximumStockLevel();
    }

    private boolean isEligibleRecipient(
            MedicineDemandAnalysisResult result
    ) {

        return isAnalysisUsable(result)

                && isActiveFacility(result.getFacilityId())

                && MedicineDemandAnalysisResult.STOCK_SETTINGS_CONFIGURED
                .equals(result.getStockSettingsStatus())

                && result.getReorderLevel() != null

                && result.getUsableStock() != null

                && result.getUsableStock()
                < result.getReorderLevel();
    }

    private boolean isAnalysisUsable(
            MedicineDemandAnalysisResult result
    ) {

        return MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA
                .equals(result.getAnalysisStatus());
    }

    private boolean isActiveFacility(UUID facilityId) {

        if (facilityId == null) {
            return false;
        }

        return facilityRepository.existsByFacilityIdAndStatus(
                facilityId,
                FACILITY_STATUS_ACTIVE
        );
    }

    private int getRiskPriority(
            MedicineDemandAnalysisResult result
    ) {

        String riskLevel = result.getRiskLevel();

        if (MedicineDemandAnalysisResult.RISK_CRITICAL.equals(riskLevel)) {
            return 1;
        }

        if (MedicineDemandAnalysisResult.RISK_HIGH.equals(riskLevel)) {
            return 2;
        }

        if (MedicineDemandAnalysisResult.RISK_MEDIUM.equals(riskLevel)) {
            return 3;
        }

        if (MedicineDemandAnalysisResult.RISK_LOW.equals(riskLevel)) {
            return 4;
        }

        return 5;
    }

    @Transactional(readOnly = true)
    public List<MedicineRedistributionRecommendation>
    getRecommendations(UUID redistributionRunId) {

        if (redistributionRunId == null) {
            throw new IllegalArgumentException(
                    "Redistribution run ID is required."
            );
        }

        MedicineRedistributionRun run =
                redistributionRunRepository.findById(redistributionRunId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Redistribution run was not found."
                        ));

        if (!MedicineRedistributionRun.STATUS_SUCCESS.equals(
                run.getStatus()
        )) {
            throw new IllegalStateException(
                    "Recommendations are available only for "
                            + "successful redistribution runs."
            );
        }

        return recommendationRepository
                .findByRedistributionRunIdOrderByCreatedAtAsc(
                        redistributionRunId
                );
    }
}