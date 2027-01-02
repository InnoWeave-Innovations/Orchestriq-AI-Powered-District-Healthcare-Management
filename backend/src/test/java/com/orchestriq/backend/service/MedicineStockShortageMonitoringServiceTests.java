package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineStockSettings;
import com.orchestriq.backend.entity.MedicineStockShortageOccurrence;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineStockSettingsRepository;
import com.orchestriq.backend.repository.MedicineStockShortageOccurrenceRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineStockShortageMonitoringServiceTests {

    @Mock
    private MedicineStockSettingsRepository settingsRepository;

    @Mock
    private MedicineInventoryRepository inventoryRepository;

    @Mock
    private MedicineStockShortageOccurrenceRepository occurrenceRepository;

    private MedicineStockShortageMonitoringService service;
    private UUID facilityId;
    private UUID medicineId;

    @BeforeEach
    void setUp() {
        service = new MedicineStockShortageMonitoringService(
                settingsRepository, inventoryRepository, occurrenceRepository);
        facilityId = UUID.randomUUID();
        medicineId = UUID.randomUUID();
    }

    private MedicineStockSettings settings(int reorderLevel) {
        return MedicineStockSettings.create(
                facilityId, medicineId, 0, reorderLevel, Math.max(reorderLevel, 300));
    }

    @Test
    void createsOccurrenceWhenUsableStockFallsBelowReorderLevel() {
        when(settingsRepository.findByFacilityIdAndMedicineId(facilityId, medicineId))
                .thenReturn(Optional.of(settings(100)));
        when(inventoryRepository.sumUsableOperationalStock(
                eq(facilityId), eq(medicineId),
                eq(MedicineInventory.CLASSIFICATION_OPERATIONAL), any()))
                .thenReturn(95L);
        when(occurrenceRepository.findFirstByFacilityIdAndMedicineIdAndStatus(
                facilityId, medicineId, MedicineStockShortageOccurrence.STATUS_ACTIVE))
                .thenReturn(Optional.empty());

        service.evaluate(facilityId, medicineId);

        verify(occurrenceRepository).saveAndFlush(argThat(o ->
                o.getFacilityId().equals(facilityId)
                        && o.getMedicineId().equals(medicineId)
                        && o.getReorderLevel() == 100
                        && o.getLatestUsableStock() == 95
                        && MedicineStockShortageOccurrence.STATUS_ACTIVE.equals(o.getStatus())));
    }

    @Test
    void updatesExistingActiveOccurrenceWithoutCreatingDuplicate() {
        MedicineStockShortageOccurrence active =
                MedicineStockShortageOccurrence.create(facilityId, medicineId, 100, 95);
        when(settingsRepository.findByFacilityIdAndMedicineId(facilityId, medicineId))
                .thenReturn(Optional.of(settings(100)));
        when(inventoryRepository.sumUsableOperationalStock(
                eq(facilityId), eq(medicineId),
                eq(MedicineInventory.CLASSIFICATION_OPERATIONAL), any()))
                .thenReturn(75L);
        when(occurrenceRepository.findFirstByFacilityIdAndMedicineIdAndStatus(
                facilityId, medicineId, MedicineStockShortageOccurrence.STATUS_ACTIVE))
                .thenReturn(Optional.of(active));

        service.evaluate(facilityId, medicineId);

        assertEquals(75, active.getLatestUsableStock());
        assertEquals(MedicineStockShortageOccurrence.STATUS_ACTIVE, active.getStatus());
        verify(occurrenceRepository).saveAndFlush(active);
    }

    @Test
    void recoversActiveOccurrenceWhenStockReachesReorderLevel() {
        MedicineStockShortageOccurrence active =
                MedicineStockShortageOccurrence.create(facilityId, medicineId, 100, 75);
        when(settingsRepository.findByFacilityIdAndMedicineId(facilityId, medicineId))
                .thenReturn(Optional.of(settings(100)));
        when(inventoryRepository.sumUsableOperationalStock(
                eq(facilityId), eq(medicineId),
                eq(MedicineInventory.CLASSIFICATION_OPERATIONAL), any()))
                .thenReturn(100L);
        when(occurrenceRepository.findFirstByFacilityIdAndMedicineIdAndStatus(
                facilityId, medicineId, MedicineStockShortageOccurrence.STATUS_ACTIVE))
                .thenReturn(Optional.of(active));

        service.evaluate(facilityId, medicineId);

        assertEquals(MedicineStockShortageOccurrence.STATUS_RECOVERED, active.getStatus());
        assertEquals(100, active.getLatestUsableStock());
        assertNotNull(active.getRecoveredAt());
        verify(occurrenceRepository).saveAndFlush(active);
    }

    @Test
    void safelySkipsPairWithoutStockSettings() {
        when(settingsRepository.findByFacilityIdAndMedicineId(facilityId, medicineId))
                .thenReturn(Optional.empty());

        service.evaluate(facilityId, medicineId);

        verifyNoInteractions(inventoryRepository, occurrenceRepository);
    }
    @Test
    void doesNotCreateOccurrenceWhenStockIsAtOrAboveReorderLevel() {
        when(settingsRepository.findByFacilityIdAndMedicineId(facilityId, medicineId))
                .thenReturn(Optional.of(settings(100)));
        when(inventoryRepository.sumUsableOperationalStock(
                eq(facilityId), eq(medicineId),
                eq(MedicineInventory.CLASSIFICATION_OPERATIONAL), any()))
                .thenReturn(110L);
        when(occurrenceRepository.findFirstByFacilityIdAndMedicineIdAndStatus(
                facilityId, medicineId, MedicineStockShortageOccurrence.STATUS_ACTIVE))
                .thenReturn(Optional.empty());

        service.evaluate(facilityId, medicineId);

        verify(occurrenceRepository, never()).saveAndFlush(any());
    }

    @Test
    void createsNewOccurrenceAfterPreviousOccurrenceHasRecovered() {
        when(settingsRepository.findByFacilityIdAndMedicineId(facilityId, medicineId))
                .thenReturn(Optional.of(settings(100)));
        when(inventoryRepository.sumUsableOperationalStock(
                eq(facilityId), eq(medicineId),
                eq(MedicineInventory.CLASSIFICATION_OPERATIONAL), any()))
                .thenReturn(90L);
        // Recovered occurrences are not returned by the ACTIVE lookup.
        when(occurrenceRepository.findFirstByFacilityIdAndMedicineIdAndStatus(
                facilityId, medicineId, MedicineStockShortageOccurrence.STATUS_ACTIVE))
                .thenReturn(Optional.empty());

        service.evaluate(facilityId, medicineId);

        verify(occurrenceRepository).saveAndFlush(argThat(o ->
                o.getLatestUsableStock() == 90
                        && MedicineStockShortageOccurrence.STATUS_ACTIVE.equals(o.getStatus())));
    }

}
