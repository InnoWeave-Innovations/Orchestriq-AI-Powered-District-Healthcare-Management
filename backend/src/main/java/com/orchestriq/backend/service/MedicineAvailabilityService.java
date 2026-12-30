
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.MedicineAvailabilityResponse;
import com.orchestriq.backend.entity.Medicine;
import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MedicineAvailabilityService {

    private static final String OPERATIONAL = "OPERATIONAL";
    private static final String ACTIVE = "ACTIVE";

    private final MedicineInventoryRepository inventoryRepository;
    private final MedicineRepository medicineRepository;
    private final MedicineDemandAnalysisAccessService accessService;

    public MedicineAvailabilityService(
            MedicineInventoryRepository inventoryRepository,
            MedicineRepository medicineRepository,
            MedicineDemandAnalysisAccessService accessService
    ) {
        this.inventoryRepository = inventoryRepository;
        this.medicineRepository = medicineRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<MedicineAvailabilityResponse> getDoctorAvailability(
            UUID userId,
            UUID facilityId
    ) {
        UUID verifiedFacilityId =
                accessService.requireDoctorFacility(userId, facilityId);

        LocalDate today = LocalDate.now(
                ZoneId.of("Asia/Kolkata")
        );

        List<Medicine> activeMedicines =
                medicineRepository.findByStatus(ACTIVE);

        List<MedicineInventory> facilityInventory =
                inventoryRepository.findByFacilityId(verifiedFacilityId);

        Map<UUID, Long> availableStockByMedicine =
                facilityInventory.stream()
                        .filter(inventory ->
                                OPERATIONAL.equals(
                                        inventory.getInventoryClassification()
                                )
                        )
                        .filter(inventory ->
                                inventory.getExpiryDate() != null
                                        && !inventory.getExpiryDate().isBefore(today)
                        )
                        .filter(inventory ->
                                inventory.getAvailableQuantity() != null
                                        && inventory.getAvailableQuantity() > 0
                        )
                        .collect(Collectors.groupingBy(
                                MedicineInventory::getMedicineId,
                                Collectors.summingLong(
                                        inventory ->
                                                inventory.getAvailableQuantity().longValue()
                                )
                        ));

        return activeMedicines.stream()
                .map(medicine ->
                        MedicineAvailabilityResponse.from(
                                medicine,
                                availableStockByMedicine.getOrDefault(
                                        medicine.getMedicineId(),
                                        0L
                                )
                        )
                )
                .toList();
    }
}
