
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.StockAdjustmentRequest;
import com.orchestriq.backend.dto.StockAdjustmentResponse;

import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Medicine;
import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineStockTransaction;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineRepository;
import com.orchestriq.backend.repository.MedicineStockTransactionRepository;
import com.orchestriq.backend.repository.UserRepository;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class MedicineStockAdjustmentService {

    private static final UUID DISTRICT_ADMIN_ROLE =
            UUID.fromString("5846fdce-e4ec-485f-a4a0-2f234f8cfcd6");

    private static final UUID HOSPITAL_ADMIN_ROLE =
            UUID.fromString("04eb8cbb-d05c-44cc-872f-79fd1823a26c");

    private static final UUID HOSPITAL_STAFF_ROLE =
            UUID.fromString("224e0eda-ad7b-474d-9251-f6d91b73dc92");

    private static final UUID PHARMACIST_DESIGNATION =
            UUID.fromString("ee64b755-5c26-4354-b6ec-0e348b626107");

    private final MedicineInventoryRepository inventoryRepository;
    private final MedicineStockTransactionRepository transactionRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final MedicineRepository medicineRepository;
    private final UserRepository userRepository;
    private final MedicineStockShortageMonitoringService shortageMonitoringService;

    public MedicineStockAdjustmentService(
            MedicineInventoryRepository inventoryRepository,
            MedicineStockTransactionRepository transactionRepository,
            HealthcareFacilityRepository facilityRepository,
            MedicineRepository medicineRepository,
            UserRepository userRepository
    ) {
        this(inventoryRepository, transactionRepository, facilityRepository,
                medicineRepository, userRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public MedicineStockAdjustmentService(
            MedicineInventoryRepository inventoryRepository,
            MedicineStockTransactionRepository transactionRepository,
            HealthcareFacilityRepository facilityRepository,
            MedicineRepository medicineRepository,
            UserRepository userRepository,
            MedicineStockShortageMonitoringService shortageMonitoringService
    ) {
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
        this.facilityRepository = facilityRepository;
        this.medicineRepository = medicineRepository;
        this.userRepository = userRepository;
        this.shortageMonitoringService = shortageMonitoringService;
    }

    @Transactional
    public StockAdjustmentResponse adjustStock(
            StockAdjustmentRequest request,
            UUID authenticatedUserId
    ) {

        // 1. Validate authenticated user
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "Inactive users cannot adjust medicine stock"
            );
        }

        // 2. Validate adjustment permissions
        UUID assignedFacilityId = null;

        if (DISTRICT_ADMIN_ROLE.equals(user.getRoleId())) {

            // District Admin can adjust stock at any active facility.

        } else if (HOSPITAL_ADMIN_ROLE.equals(user.getRoleId())) {

            assignedFacilityId = user.getFacilityId();

        } else if (HOSPITAL_STAFF_ROLE.equals(user.getRoleId())) {

            if (!PHARMACIST_DESIGNATION.equals(user.getDesignationId())) {
                throw new AccessDeniedException(
                        "Only Pharmacists are authorized to adjust stock"
                );
            }

            assignedFacilityId = user.getFacilityId();

        } else {
            throw new AccessDeniedException(
                    "You are not authorized to adjust medicine stock"
            );
        }

        if (!DISTRICT_ADMIN_ROLE.equals(user.getRoleId())
                && assignedFacilityId == null) {
            throw new AccessDeniedException(
                    "User is not assigned to a facility"
            );
        }

        // 3. Validate request
        if (request == null) {
            throw new IllegalArgumentException(
                    "Stock adjustment request is required"
            );
        }

        if (request.getInventoryId() == null) {
            throw new IllegalArgumentException(
                    "Inventory ID is required"
            );
        }

        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new IllegalArgumentException(
                    "Adjustment quantity must be greater than zero"
            );
        }

        // Validate adjustment type before processing it
        if (request.getAdjustmentType() == null
                || request.getAdjustmentType().isBlank()) {
            throw new IllegalArgumentException(
                    "Adjustment type is required"
            );
        }

        String adjustmentType = request.getAdjustmentType()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!adjustmentType.equals("ADJUSTMENT_IN")
                && !adjustmentType.equals("ADJUSTMENT_OUT")) {
            throw new IllegalArgumentException(
                    "Adjustment type must be ADJUSTMENT_IN or ADJUSTMENT_OUT"
            );
        }

        // Read immutable facility/medicine identifiers first, then lock the pair settings
        // before acquiring the inventory row lock (consistent lock order).
        MedicineInventory inventoryReference = inventoryRepository.findById(request.getInventoryId())
                .orElseThrow(() -> new EntityNotFoundException("Inventory batch not found"));
        if (shortageMonitoringService != null) {
            shortageMonitoringService.lockFacilityMedicine(
                    inventoryReference.getFacilityId(), inventoryReference.getMedicineId());
        }

        // 4. Retrieve and lock inventory batch
        MedicineInventory inventory = inventoryRepository
                .findByIdForUpdate(request.getInventoryId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Inventory batch not found"));

        // 5. Verify facility-level authorization
        if (assignedFacilityId != null
                && !assignedFacilityId.equals(inventory.getFacilityId())) {
            throw new AccessDeniedException(
                    "You cannot adjust stock belonging to another facility"
            );
        }

        // 6. Validate facility
        HealthcareFacility facility = facilityRepository
                .findById(inventory.getFacilityId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Healthcare facility not found"));

        if (!"ACTIVE".equalsIgnoreCase(facility.getStatus())) {
            throw new IllegalArgumentException(
                    "Stock cannot be adjusted at an inactive facility"
            );
        }

        // 7. Validate medicine
        Medicine medicine = medicineRepository
                .findById(inventory.getMedicineId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Medicine not found"));

        if (!"ACTIVE".equalsIgnoreCase(medicine.getStatus())) {
            throw new IllegalArgumentException(
                    "Inactive medicine stock cannot be adjusted"
            );
        }

        // 8. Validate adjustment reason
        String reason = request.getReason() == null
                ? ""
                : request.getReason().trim();

        if (reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException(
                    "A valid adjustment reason is required"
            );
        }

        // 9. Capture previous stock quantity
        int previousQuantity = inventory.getAvailableQuantity();

        // 10. Perform adjustment
        if (adjustmentType.equals("ADJUSTMENT_IN")) {

            inventory.adjustStockIn(request.getQuantity());

        } else {

            inventory.adjustStockOut(request.getQuantity());
        }

        // 11. Save updated inventory
        MedicineInventory savedInventory =
                inventoryRepository.saveAndFlush(inventory);

        int newQuantity = savedInventory.getAvailableQuantity();

        // 12. Create immutable audit transaction
        String transactionRemarks = "Reason: " + reason;

        if (request.getRemarks() != null
                && !request.getRemarks().isBlank()) {
            transactionRemarks += " | Remarks: "
                    + request.getRemarks().trim();
        }


// 12. Create immutable audit transaction

        String transactionPurpose =
                MedicineInventory.CLASSIFICATION_TEST.equals(
                        savedInventory.getInventoryClassification()
                )
                        ? MedicineStockTransaction.PURPOSE_TEST
                        : MedicineStockTransaction.PURPOSE_ADJUSTMENT;

        MedicineStockTransaction transaction =
                MedicineStockTransaction.create(
                        savedInventory.getInventoryId(),
                        adjustmentType,
                        request.getQuantity(),
                        previousQuantity,
                        newQuantity,
                        null,
                        request.getReferenceNumber(),
                        transactionRemarks,
                        authenticatedUserId,
                        transactionPurpose,
                        OffsetDateTime.now(ZoneId.of("Asia/Kolkata")),
                        null
                );

        transaction.setMovementOrigin(
                MedicineStockTransaction.ORIGIN_ADJUSTMENT
        );

        MedicineStockTransaction savedTransaction =
                transactionRepository.saveAndFlush(transaction);

        if (shortageMonitoringService != null) {
            shortageMonitoringService.evaluate(
                    savedInventory.getFacilityId(), savedInventory.getMedicineId());
        }

        // 13. Prepare response
        StockAdjustmentResponse response =
                new StockAdjustmentResponse();

        response.setTransactionId(savedTransaction.getTransactionId());
        response.setInventoryId(savedInventory.getInventoryId());
        response.setFacilityId(savedInventory.getFacilityId());
        response.setMedicineId(savedInventory.getMedicineId());

        response.setBatchNumber(savedInventory.getBatchNumber());
        response.setAdjustmentType(savedTransaction.getTransactionType());

        response.setAdjustedQuantity(savedTransaction.getQuantity());
        response.setPreviousQuantity(savedTransaction.getPreviousQuantity());
        response.setNewQuantity(savedTransaction.getNewQuantity());

        response.setReason(reason);
        response.setReferenceNumber(savedTransaction.getReferenceNumber());
        response.setRemarks(savedTransaction.getRemarks());

        response.setPerformedBy(savedTransaction.getPerformedBy());
        response.setTransactionDate(savedTransaction.getTransactionDate());

        return response;
    }
}
