package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineStockSettings;
import com.orchestriq.backend.entity.MedicineStockShortageOccurrence;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineStockSettingsRepository;
import com.orchestriq.backend.repository.MedicineStockShortageOccurrenceRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.UUID;

@Service
public class MedicineStockShortageMonitoringService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final MedicineStockSettingsRepository settingsRepository;
    private final MedicineInventoryRepository inventoryRepository;
    private final MedicineStockShortageOccurrenceRepository occurrenceRepository;

    public MedicineStockShortageMonitoringService(
            MedicineStockSettingsRepository settingsRepository,
            MedicineInventoryRepository inventoryRepository,
            MedicineStockShortageOccurrenceRepository occurrenceRepository
    ) {
        this.settingsRepository = settingsRepository;
        this.inventoryRepository = inventoryRepository;
        this.occurrenceRepository = occurrenceRepository;
    }

    /**
     * Must be called before acquiring inventory batch locks. The existing unique
     * facility-medicine settings row serializes every stock mutation for that pair.
     * Missing settings are intentionally tolerated; no threshold is configured.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockFacilityMedicine(UUID facilityId, UUID medicineId) {
        if (facilityId == null || medicineId == null) {
            throw new IllegalArgumentException("Facility and medicine are required for stock monitoring");
        }
        settingsRepository.findForUpdate(facilityId, medicineId);
    }

    /** Lock several pairs in deterministic order to reduce transfer deadlocks. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockFacilityMedicines(UUID facilityId, Collection<UUID> medicineIds) {
        if (facilityId == null || medicineIds == null) {
            throw new IllegalArgumentException("Facility and medicine IDs are required for stock monitoring");
        }
        medicineIds.stream()
                .filter(id -> id != null)
                .distinct()
                .sorted(Comparator.comparing(UUID::toString))
                .forEach(id -> lockFacilityMedicine(facilityId, id));
    }

    /**
     * Evaluates only one affected facility-medicine pair. This method is called
     * after inventory and ledger writes, but before the enclosing transaction commits.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void evaluate(UUID facilityId, UUID medicineId) {
        MedicineStockSettings settings = settingsRepository
                .findByFacilityIdAndMedicineId(facilityId, medicineId)
                .orElse(null);

        if (settings == null) {
            return;
        }

        int reorderLevel = settings.getReorderLevel();
        long stock = inventoryRepository.sumUsableOperationalStock(
                facilityId,
                medicineId,
                MedicineInventory.CLASSIFICATION_OPERATIONAL,
                LocalDate.now(BUSINESS_ZONE)
        );

        if (stock > Integer.MAX_VALUE) {
            throw new IllegalStateException("Usable medicine stock exceeds supported integer range");
        }
        int usableStock = Math.toIntExact(stock);

        MedicineStockShortageOccurrence active = occurrenceRepository
                .findFirstByFacilityIdAndMedicineIdAndStatus(
                        facilityId,
                        medicineId,
                        MedicineStockShortageOccurrence.STATUS_ACTIVE
                )
                .orElse(null);

        if (usableStock < reorderLevel) {
            if (active == null) {
                occurrenceRepository.saveAndFlush(
                        MedicineStockShortageOccurrence.create(
                                facilityId,
                                medicineId,
                                reorderLevel,
                                usableStock
                        )
                );
            } else {
                active.updateActiveStock(reorderLevel, usableStock);
                occurrenceRepository.saveAndFlush(active);
            }
            return;
        }

        if (active != null) {
            active.recover(reorderLevel, usableStock);
            occurrenceRepository.saveAndFlush(active);
        }
    }
}
