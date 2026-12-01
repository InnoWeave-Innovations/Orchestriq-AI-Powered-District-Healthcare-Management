
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.*;

import com.orchestriq.backend.entity.Medicine;

import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.repository.MedicineRepository;

import com.orchestriq.backend.exception.ResourceConflictException;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class MedicineService {

    private final MedicineRepository medicineRepository;

    public MedicineService(MedicineRepository medicineRepository) {
        this.medicineRepository = medicineRepository;
    }

    // 1. CREATE MEDICINE
    public MedicineResponse createMedicine(
            CreateMedicineRequest request,
            UUID createdBy
    ) {

        boolean duplicateExists =
                medicineRepository
                        .existsByGenericNameIgnoreCaseAndStrengthIgnoreCaseAndDosageFormIgnoreCaseAndRouteOfAdministrationIgnoreCase(
                                request.getGenericName(),
                                request.getStrength(),
                                request.getDosageForm(),
                                request.getRouteOfAdministration()
                        );

        if (duplicateExists) {
            throw new ResourceConflictException(
                    "This medicine already exists in the medicine master"
            );
        }

        Medicine medicine = Medicine.create(
                request.getGenericName(),
                request.getBrandName(),
                request.getStrength(),
                request.getDosageForm(),
                request.getRouteOfAdministration(),
                request.getCategory(),
                request.getManufacturer(),
                request.getDescription(),
                createdBy
        );

        Medicine savedMedicine = medicineRepository.save(medicine);

        return mapToResponse(savedMedicine);
    }

    // 2. GET ALL MEDICINES
    public List<MedicineResponse> getAllMedicines() {

        return medicineRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 3. GET MEDICINE BY ID
    public MedicineResponse getMedicineById(UUID medicineId) {

        Medicine medicine = medicineRepository.findById(medicineId)
                .orElseThrow(() ->
                        new RuntimeException("Medicine not found")
                );

        return mapToResponse(medicine);
    }

    // 4. UPDATE MEDICINE
    public MedicineResponse updateMedicine(
            UUID medicineId,
            UpdateMedicineRequest request
    ) {

        Medicine medicine = medicineRepository.findById(medicineId)
                .orElseThrow(() ->
                        new RuntimeException("Medicine not found")
                );

        medicine.updateDetails(
                request.getGenericName(),
                request.getBrandName(),
                request.getStrength(),
                request.getDosageForm(),
                request.getRouteOfAdministration(),
                request.getCategory(),
                request.getManufacturer(),
                request.getDescription()
        );

        Medicine updatedMedicine = medicineRepository.save(medicine);

        return mapToResponse(updatedMedicine);
    }

    // 5. ACTIVATE / DEACTIVATE MEDICINE
    public MedicineResponse updateMedicineStatus(
            UUID medicineId,
            UpdateMedicineStatusRequest request) {

        Medicine medicine = medicineRepository.findById(medicineId)
                .orElseThrow(() ->
                        new RuntimeException("Medicine not found")
                );

        medicine.changeStatus(request.status());

        Medicine updatedMedicine = medicineRepository.save(medicine);

        return mapToResponse(updatedMedicine);
    }

    // 6. SEARCH BY GENERIC NAME
    public List<MedicineResponse> searchByGenericName(String genericName) {

        return medicineRepository
                .findByGenericNameContainingIgnoreCase(genericName)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 7. SEARCH BY BRAND NAME
    public List<MedicineResponse> searchByBrandName(String brandName) {

        return medicineRepository
                .findByBrandNameContainingIgnoreCase(brandName)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 8. FILTER BY CATEGORY
    public List<MedicineResponse> filterByCategory(String category) {

        return medicineRepository.findByCategory(category)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 9. FILTER BY STATUS
    public List<MedicineResponse> filterByStatus(String status) {

        return medicineRepository.findByStatus(status)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 10. ENTITY TO RESPONSE DTO MAPPING
    private MedicineResponse mapToResponse(Medicine medicine) {

        return new MedicineResponse(
                medicine.getMedicineId(),
                medicine.getMedicineCode(),
                medicine.getGenericName(),
                medicine.getBrandName(),
                medicine.getStrength(),
                medicine.getDosageForm(),
                medicine.getRouteOfAdministration(),
                medicine.getCategory(),
                medicine.getManufacturer(),
                medicine.getDescription(),
                medicine.getStatus()
        );
    }
}
