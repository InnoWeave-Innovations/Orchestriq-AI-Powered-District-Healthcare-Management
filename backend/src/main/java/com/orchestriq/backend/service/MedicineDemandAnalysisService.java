
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Medicine;
import com.orchestriq.backend.entity.MedicineDemandAnalysisResult;
import com.orchestriq.backend.entity.MedicineDemandAnalysisRun;
import com.orchestriq.backend.entity.MedicineDemandAnalysisSpike;
import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineInventoryDailyHistory;
import com.orchestriq.backend.entity.MedicineStockSettings;
import com.orchestriq.backend.entity.MedicineStockTransaction;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisResultRepository;
import com.orchestriq.backend.repository.MedicineDemandAnalysisSpikeRepository;
import com.orchestriq.backend.repository.MedicineInventoryDailyHistoryRepository;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineRepository;
import com.orchestriq.backend.repository.MedicineStockSettingsRepository;
import com.orchestriq.backend.repository.MedicineStockTransactionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MedicineDemandAnalysisService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    private static final int OBSERVATION_DAYS = 90;
    private static final int MINIMUM_AVAILABLE_DAYS = 7;
    private static final int FORECAST_DAYS = 30;

    private static final BigDecimal SPIKE_MULTIPLIER =
            BigDecimal.valueOf(3);

    private static final int DECIMAL_SCALE = 6;

    private final HealthcareFacilityRepository facilityRepository;
    private final MedicineRepository medicineRepository;
    private final MedicineInventoryRepository inventoryRepository;
    private final MedicineInventoryDailyHistoryRepository historyRepository;
    private final MedicineStockTransactionRepository transactionRepository;
    private final MedicineStockSettingsRepository settingsRepository;
    private final MedicineDemandAnalysisResultRepository resultRepository;
    private final MedicineDemandAnalysisSpikeRepository spikeRepository;
    private final MedicineInventoryDailyHistoryService historyService;

    public MedicineDemandAnalysisService(
            HealthcareFacilityRepository facilityRepository,
            MedicineRepository medicineRepository,
            MedicineInventoryRepository inventoryRepository,
            MedicineInventoryDailyHistoryRepository historyRepository,
            MedicineStockTransactionRepository transactionRepository,
            MedicineStockSettingsRepository settingsRepository,
            MedicineDemandAnalysisResultRepository resultRepository,
            MedicineDemandAnalysisSpikeRepository spikeRepository,
            MedicineInventoryDailyHistoryService historyService
    ) {
        this.facilityRepository = facilityRepository;
        this.medicineRepository = medicineRepository;
        this.inventoryRepository = inventoryRepository;
        this.historyRepository = historyRepository;
        this.transactionRepository = transactionRepository;
        this.settingsRepository = settingsRepository;
        this.resultRepository = resultRepository;
        this.spikeRepository = spikeRepository;
        this.historyService = historyService;
    }

    /**
     * Calculates and persists all facility-medicine results
     * for an existing RUNNING analysis run.
     *
     * Run creation and failure-state management are handled
     * by the separate orchestration layer.
     */
    @Transactional
    public List<MedicineDemandAnalysisResult> generateResults(
            MedicineDemandAnalysisRun run
    ) {
        validateRun(run);

        LocalDate analysisDate = run.getAnalysisDate();

        LocalDate startDate = analysisDate.minusDays(
                OBSERVATION_DAYS - 1
        );

        List<HealthcareFacility> facilities =
                facilityRepository.findByStatus("ACTIVE");

        UUID requestedFacilityId = run.getFacilityId();

        if (requestedFacilityId != null) {

            facilities = facilities.stream()
                    .filter(facility ->
                            requestedFacilityId.equals(
                                    facility.getFacilityId()
                            )
                    )
                    .toList();

            if (facilities.isEmpty()) {
                throw new IllegalStateException(
                        "The facility assigned to this analysis run "
                                + "is not active or does not exist."
                );
            }
        }

        if (requestedFacilityId != null) {

            facilities = facilities.stream()
                    .filter(facility ->
                            requestedFacilityId.equals(facility.getFacilityId()))
                    .toList();

            if (facilities.isEmpty()) {
                throw new IllegalStateException(
                        "The facility assigned to this analysis run "
                                + "is not active or does not exist."
                );
            }
        }

        List<Medicine> medicines =
                medicineRepository.findByStatus("ACTIVE");

        if (facilities.isEmpty() || medicines.isEmpty()) {
            return List.of();
        }

        List<UUID> facilityIds = facilities.stream()
                .map(HealthcareFacility::getFacilityId)
                .toList();

        List<MedicineInventory> inventories =
                inventoryRepository.findByFacilityIdIn(facilityIds);

        /*
         * Rebuild all inventory histories before analysis.
         * Backdated ledger movements are reflected in history.
         */
        for (MedicineInventory inventory : inventories) {
            historyService.rebuildInventoryHistory(
                    inventory.getInventoryId()
            );
        }

        List<UUID> inventoryIds = inventories.stream()
                .map(MedicineInventory::getInventoryId)
                .toList();

        Map<UUID, MedicineInventory> inventoryById =
                inventories.stream().collect(Collectors.toMap(
                        MedicineInventory::getInventoryId,
                        inventory -> inventory
                ));

        List<MedicineInventoryDailyHistory> histories =
                inventoryIds.isEmpty()
                        ? List.of()
                        : historyRepository
                        .findByInventoryIdInAndHistoryDateBetweenOrderByInventoryIdAscHistoryDateAsc(
                                inventoryIds,
                                startDate,
                                analysisDate
                        );

        OffsetDateTime transactionStart =
                startDate.atStartOfDay(BUSINESS_ZONE).toOffsetDateTime();

        OffsetDateTime transactionEnd =
                analysisDate.plusDays(1)
                        .atStartOfDay(BUSINESS_ZONE)
                        .toOffsetDateTime();

        List<MedicineStockTransaction> transactions =
                inventoryIds.isEmpty()
                        ? List.of()
                        : transactionRepository.findTransactionsForAnalysis(
                        inventoryIds,
                        transactionStart,
                        transactionEnd
                );

        Map<FacilityMedicineKey, PairMetrics> metrics =
                new HashMap<>();

        /*
         * Create an empty metrics object for every active
         * facility-medicine combination.
         */
        for (HealthcareFacility facility : facilities) {
            for (Medicine medicine : medicines) {

                metrics.put(
                        new FacilityMedicineKey(
                                facility.getFacilityId(),
                                medicine.getMedicineId()
                        ),
                        new PairMetrics()
                );
            }
        }

        /*
         * Calculate usable stock as of the analysis date.
         * Use daily closing balances rather than today's live inventory.
         * TEST and batches expired on the analysis date are excluded.
         */
        Map<UUID, MedicineInventoryDailyHistory> historyByInventoryId =
                histories.stream()
                        .filter(history ->
                                analysisDate.equals(history.getHistoryDate()))
                        .collect(Collectors.toMap(
                                MedicineInventoryDailyHistory::getInventoryId,
                                history -> history,
                                (first, second) -> first
                        ));

        for (MedicineInventory inventory : inventories) {

            if (!MedicineInventory.CLASSIFICATION_OPERATIONAL
                    .equals(inventory.getInventoryClassification())) {
                continue;
            }

            if (inventory.getExpiryDate().isBefore(analysisDate)) {
                continue;
            }

            MedicineInventoryDailyHistory history =
                    historyByInventoryId.get(inventory.getInventoryId());

            if (history == null) {
                continue;
            }

            FacilityMedicineKey key = new FacilityMedicineKey(
                    inventory.getFacilityId(),
                    inventory.getMedicineId()
            );

            PairMetrics pair = metrics.get(key);

            if (pair != null) {
                pair.usableStock += Math.max(
                        0L,
                        safeLong(history.getClosingQuantity())
                );
            }
        }

        /*
         * Aggregate available days from daily history.
         *
         * A day is available if usable stock existed at any
         * point during that day in an unexpired OPERATIONAL batch.
         */
        for (MedicineInventoryDailyHistory history : histories) {

            MedicineInventory inventory =
                    inventoryById.get(history.getInventoryId());

            if (inventory == null) {
                continue;
            }

            if (!MedicineInventory.CLASSIFICATION_OPERATIONAL
                    .equals(history.getInventoryClassification())) {
                continue;
            }

            if (history.getExpiryDate().isBefore(
                    history.getHistoryDate())) {
                continue;
            }

            FacilityMedicineKey key = new FacilityMedicineKey(
                    inventory.getFacilityId(),
                    inventory.getMedicineId()
            );

            PairMetrics pair = metrics.get(key);

            if (pair == null) {
                continue;
            }

            LocalDate date = history.getHistoryDate();

            DailyMetrics daily =
                    pair.dailyHistory.computeIfAbsent(
                            date,
                            ignored -> new DailyMetrics()
                    );

            if (safeLong(history.getPeakQuantity()) > 0) {
                daily.hadUsableStock = true;
            }
        }

        /*
         * Aggregate reversal quantities by original transaction.
         *
         * The repository query also returns original transactions
         * referenced by reversals inside the observation period.
         */
        Map<UUID, Long> reversalQuantityByOriginalId =
                new HashMap<>();

        for (MedicineStockTransaction transaction : transactions) {

            UUID originalTransactionId =
                    transaction.getReversesTransactionId();

            if (originalTransactionId == null) {
                continue;
            }

            reversalQuantityByOriginalId.merge(
                    originalTransactionId,
                    safeLong(transaction.getQuantity()),
                    Long::sum
            );
        }

        /*
         * Calculate net consumption from original CONSUMPTION
         * transactions that actually occurred inside the window.
         *
         * Original transactions retrieved only because they are
         * referenced by a reversal are not counted if they predate
         * the observation window.
         */
        for (MedicineStockTransaction transaction : transactions) {

            if (!MedicineStockTransaction.PURPOSE_CONSUMPTION
                    .equals(transaction.getTransactionPurpose())) {
                continue;
            }

            if (transaction.getReversesTransactionId() != null) {
                continue;
            }

            LocalDate consumptionDate = transaction.getTransactionDate()
                    .atZoneSameInstant(BUSINESS_ZONE)
                    .toLocalDate();

            if (consumptionDate.isBefore(startDate)
                    || consumptionDate.isAfter(analysisDate)) {
                continue;
            }

            MedicineInventory inventory =
                    inventoryById.get(transaction.getInventoryId());

            if (inventory == null
                    || !MedicineInventory.CLASSIFICATION_OPERATIONAL
                    .equals(inventory.getInventoryClassification())) {
                continue;
            }

            long originalQuantity =
                    safeLong(transaction.getQuantity());

            long reversedQuantity =
                    reversalQuantityByOriginalId.getOrDefault(
                            transaction.getTransactionId(),
                            0L
                    );

            if (reversedQuantity > originalQuantity) {
                throw new IllegalStateException(
                        "Reversal quantity exceeds original consumption "
                                + "for transaction "
                                + transaction.getTransactionId()
                );
            }

            long netQuantity =
                    originalQuantity - reversedQuantity;

            if (netQuantity == 0) {
                continue;
            }

            FacilityMedicineKey key = new FacilityMedicineKey(
                    inventory.getFacilityId(),
                    inventory.getMedicineId()
            );

            PairMetrics pair = metrics.get(key);

            if (pair == null) {
                continue;
            }

            DailyMetrics daily =
                    pair.dailyConsumption.computeIfAbsent(
                            consumptionDate,
                            ignored -> new DailyMetrics()
                    );

            daily.consumption += netQuantity;
            daily.transactionCount++;
        }

        /*
         * Calculate available days and total net consumption.
         */
        for (PairMetrics pair : metrics.values()) {

            for (DailyMetrics daily : pair.dailyHistory.values()) {
                if (daily.hadUsableStock) {
                    pair.availableDays++;
                }
            }

            for (DailyMetrics daily : pair.dailyConsumption.values()) {
                pair.totalHistoricalConsumption += daily.consumption;
            }
        }

        /*
         * Load stock settings once per active facility.
         */
        Map<UUID, Map<UUID, MedicineStockSettings>> settingsByFacility =
                new HashMap<>();

        for (HealthcareFacility facility : facilities) {

            Map<UUID, MedicineStockSettings> facilitySettings =
                    settingsRepository.findByFacilityId(
                                    facility.getFacilityId()
                            )
                            .stream()
                            .collect(Collectors.toMap(
                                    MedicineStockSettings::getMedicineId,
                                    setting -> setting
                            ));

            settingsByFacility.put(
                    facility.getFacilityId(),
                    facilitySettings
            );
        }

        List<MedicineDemandAnalysisResult> results =
                new ArrayList<>();

        Map<FacilityMedicineKey, List<SpikeCandidate>> spikeCandidates =
                new HashMap<>();

        /*
         * Create exactly one result for every active
         * facility-medicine combination.
         */
        for (HealthcareFacility facility : facilities) {

            for (Medicine medicine : medicines) {

                FacilityMedicineKey key = new FacilityMedicineKey(
                        facility.getFacilityId(),
                        medicine.getMedicineId()
                );

                PairMetrics pair = metrics.get(key);

                MedicineDemandAnalysisResult result =
                        createResult(
                                run,
                                key,
                                pair,
                                settingsByFacility
                                        .get(facility.getFacilityId())
                                        .get(medicine.getMedicineId())
                        );

                List<SpikeCandidate> candidates = new ArrayList<>();

                if (result.getAverageDailyUsage() != null
                        && result.getAverageDailyUsage().signum() > 0
                        && MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA
                        .equals(result.getAnalysisStatus())) {

                    BigDecimal threshold =
                            result.getAverageDailyUsage()
                                    .multiply(SPIKE_MULTIPLIER);

                    for (Map.Entry<LocalDate, DailyMetrics> entry
                            : pair.dailyConsumption.entrySet()) {

                        DailyMetrics daily = entry.getValue();

                        BigDecimal actual =
                                BigDecimal.valueOf(daily.consumption);

                        if (actual.compareTo(threshold) > 0) {

                            BigDecimal excess =
                                    actual.subtract(threshold);

                            candidates.add(
                                    new SpikeCandidate(
                                            entry.getKey(),
                                            daily.consumption,
                                            result.getAverageDailyUsage(),
                                            threshold,
                                            excess,
                                            daily.transactionCount
                                    )
                            );
                        }
                    }
                }

                if (!MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA
                        .equals(result.getAnalysisStatus())
                        || result.getAverageDailyUsage() == null
                        || result.getAverageDailyUsage().signum() <= 0) {

                    result.setSpikeStatus(
                            MedicineDemandAnalysisResult.SPIKE_NOT_EVALUABLE
                    );

                } else if (candidates.isEmpty()) {

                    result.setSpikeStatus(
                            MedicineDemandAnalysisResult.SPIKE_NOT_DETECTED
                    );

                } else {

                    result.setSpikeStatus(
                            MedicineDemandAnalysisResult.SPIKE_DETECTED
                    );
                }

                spikeCandidates.put(key, candidates);
                results.add(result);
            }
        }

        /*
         * Persist results first to generate result IDs.
         */
        List<MedicineDemandAnalysisResult> savedResults =
                resultRepository.saveAllAndFlush(results);

        /*
         * Create spike records using generated result IDs.
         */
        List<MedicineDemandAnalysisSpike> spikes =
                new ArrayList<>();

        for (MedicineDemandAnalysisResult savedResult : savedResults) {

            FacilityMedicineKey key = new FacilityMedicineKey(
                    savedResult.getFacilityId(),
                    savedResult.getMedicineId()
            );

            List<SpikeCandidate> candidates =
                    spikeCandidates.getOrDefault(key, List.of());

            for (SpikeCandidate candidate : candidates) {

                spikes.add(
                        MedicineDemandAnalysisSpike.create(
                                savedResult.getResultId(),
                                candidate.consumptionDate(),
                                candidate.actualDailyConsumption(),
                                candidate.averageDailyUsage(),
                                candidate.spikeThreshold(),
                                candidate.excessConsumption(),
                                candidate.consumptionTransactionCount()
                        )
                );
            }
        }

        if (!spikes.isEmpty()) {
            spikeRepository.saveAll(spikes);
        }

        return savedResults;
    }

    private MedicineDemandAnalysisResult createResult(
            MedicineDemandAnalysisRun run,
            FacilityMedicineKey key,
            PairMetrics pair,
            MedicineStockSettings settings
    ) {

        MedicineDemandAnalysisResult result =
                new MedicineDemandAnalysisResult();

        result.setRunId(run.getRunId());
        result.setFacilityId(key.facilityId());
        result.setMedicineId(key.medicineId());

        result.setObservationPeriodDays(OBSERVATION_DAYS);
        result.setAvailableDays(pair.availableDays);

        result.setTotalHistoricalConsumption(
                pair.totalHistoricalConsumption
        );

        result.setUsableStock(pair.usableStock);

        result.setZeroStockWarning(pair.usableStock == 0);

        if (settings == null) {

            result.setStockSettingsStatus(
                    MedicineDemandAnalysisResult
                            .STOCK_SETTINGS_NOT_CONFIGURED
            );

        } else {

            result.setStockSettingsStatus(
                    MedicineDemandAnalysisResult
                            .STOCK_SETTINGS_CONFIGURED
            );

            result.setMinimumStockLevel(
                    settings.getMinimumStockLevel()
            );

            result.setReorderLevel(
                    settings.getReorderLevel()
            );

            result.setMaximumStockLevel(
                    settings.getMaximumStockLevel()
            );
        }

        if (pair.availableDays < MINIMUM_AVAILABLE_DAYS) {

            result.setAnalysisStatus(
                    MedicineDemandAnalysisResult.STATUS_INSUFFICIENT_DATA
            );

            result.setRiskLevel(
                    MedicineDemandAnalysisResult.RISK_UNDETERMINED
            );

            result.setAverageDailyUsage(null);
            result.setExpectedDemand(null);
            result.setDaysOfStock(null);

            result.setSpikeStatus(
                    MedicineDemandAnalysisResult.SPIKE_NOT_EVALUABLE
            );

            return result;
        }

        result.setAnalysisStatus(
                MedicineDemandAnalysisResult.STATUS_SUFFICIENT_DATA
        );

        BigDecimal adu = BigDecimal.valueOf(
                        pair.totalHistoricalConsumption
                )
                .divide(
                        BigDecimal.valueOf(pair.availableDays),
                        DECIMAL_SCALE,
                        RoundingMode.HALF_UP
                );

        BigDecimal expectedDemand =
                adu.multiply(BigDecimal.valueOf(FORECAST_DAYS))
                        .setScale(
                                DECIMAL_SCALE,
                                RoundingMode.HALF_UP
                        );

        result.setAverageDailyUsage(adu);
        result.setExpectedDemand(expectedDemand);

        if (adu.signum() == 0) {

            result.setDaysOfStock(null);

            result.setRiskLevel(
                    MedicineDemandAnalysisResult.RISK_UNDETERMINED
            );

        } else {

            BigDecimal daysOfStock =
                    BigDecimal.valueOf(pair.usableStock)
                            .divide(
                                    adu,
                                    DECIMAL_SCALE,
                                    RoundingMode.HALF_UP
                            );

            result.setDaysOfStock(daysOfStock);

            if (daysOfStock.compareTo(BigDecimal.valueOf(3)) <= 0) {

                result.setRiskLevel(
                        MedicineDemandAnalysisResult.RISK_CRITICAL
                );

            } else if (daysOfStock.compareTo(
                    BigDecimal.valueOf(7)) <= 0) {

                result.setRiskLevel(
                        MedicineDemandAnalysisResult.RISK_HIGH
                );

            } else if (daysOfStock.compareTo(
                    BigDecimal.valueOf(15)) <= 0) {

                result.setRiskLevel(
                        MedicineDemandAnalysisResult.RISK_MEDIUM
                );

            } else {

                result.setRiskLevel(
                        MedicineDemandAnalysisResult.RISK_LOW
                );
            }
        }

        return result;
    }

    private void validateRun(MedicineDemandAnalysisRun run) {

        if (run == null || run.getRunId() == null) {
            throw new IllegalArgumentException(
                    "A persisted analysis run is required."
            );
        }

        if (!MedicineDemandAnalysisRun.STATUS_RUNNING
                .equals(run.getStatus())) {
            throw new IllegalStateException(
                    "Only RUNNING analysis runs can generate results."
            );
        }

        if (run.getAnalysisDate() == null) {
            throw new IllegalArgumentException(
                    "Analysis date is required."
            );
        }
    }

    private long safeLong(Long value) {
        return value == null ? 0L : value;
    }

    private long safeLong(Integer value) {
        return value == null ? 0L : value.longValue();
    }

    private record FacilityMedicineKey(
            UUID facilityId,
            UUID medicineId
    ) {
    }

    private record SpikeCandidate(
            LocalDate consumptionDate,
            long actualDailyConsumption,
            BigDecimal averageDailyUsage,
            BigDecimal spikeThreshold,
            BigDecimal excessConsumption,
            int consumptionTransactionCount
    ) {
    }

    private static class PairMetrics {

        private long totalHistoricalConsumption;
        private long usableStock;

        private int availableDays;

        private final Map<LocalDate, DailyMetrics> dailyHistory =
                new HashMap<>();

        private final Map<LocalDate, DailyMetrics> dailyConsumption =
                new HashMap<>();
    }

    private static class DailyMetrics {

        private long consumption;
        private int transactionCount;
        private boolean hadUsableStock;
    }
}
