
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.ReceiveStockRequest;
import com.orchestriq.backend.dto.ReceiveStockResponse;
import com.orchestriq.backend.dto.IssueStockRequest;
import com.orchestriq.backend.dto.IssueStockResponse;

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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class MedicineInventoryService {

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

    public MedicineInventoryService(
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
    public MedicineInventoryService(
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

    // =========================================================
    // STOCK RECEIPT
    // =========================================================

    @Transactional
    public ReceiveStockResponse receiveStock(
            ReceiveStockRequest request,
            UUID authenticatedUserId
    ) {

        // 1. Validate authenticated user
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "Inactive users cannot receive medicine stock"
            );
        }

        // 2. Determine destination facility
        UUID facilityId;

        if (DISTRICT_ADMIN_ROLE.equals(user.getRoleId())) {

            if (request.getFacilityId() == null) {
                throw new IllegalArgumentException(
                        "Facility ID is required for District Admin"
                );
            }

            facilityId = request.getFacilityId();

        } else if (HOSPITAL_ADMIN_ROLE.equals(user.getRoleId())) {

            if (user.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital Admin is not assigned to a facility"
                );
            }

            facilityId = user.getFacilityId();

        } else {
            throw new AccessDeniedException(
                    "You are not authorized to receive medicine stock"
            );
        }

        // 3. Validate destination facility
        HealthcareFacility facility = facilityRepository.findById(facilityId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Healthcare facility not found"));

        if (!"ACTIVE".equalsIgnoreCase(facility.getStatus())) {
            throw new IllegalArgumentException(
                    "Stock cannot be received into an inactive facility"
            );
        }

        // 4. Validate medicine
        Medicine medicine = medicineRepository.findById(request.getMedicineId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Medicine not found"));

        if (!"ACTIVE".equalsIgnoreCase(medicine.getStatus())) {
            throw new IllegalArgumentException(
                    "Inactive medicines cannot be received into inventory"
            );
        }

        // 5. Validate batch information
        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new IllegalArgumentException(
                    "Received quantity must be greater than zero"
            );
        }

        if (request.getManufacturingDate() == null
                || request.getExpiryDate() == null) {
            throw new IllegalArgumentException(
                    "Manufacturing date and expiry date are required"
            );
        }

        if (!request.getExpiryDate().isAfter(request.getManufacturingDate())) {
            throw new IllegalArgumentException(
                    "Expiry date must be after manufacturing date"
            );
        }

        if (request.getExpiryDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Expired medicine batches cannot be received"
            );
        }

        String batchNumber = request.getBatchNumber() == null
                ? ""
                : request.getBatchNumber().trim();

        if (batchNumber.isBlank() || batchNumber.length() > 100) {
            throw new IllegalArgumentException(
                    "A valid batch number is required"
            );
        }

        // 6. Validate source type
        String sourceType = request.getSourceType() == null
                ? ""
                : request.getSourceType().trim().toUpperCase(Locale.ROOT);

        if (!sourceType.equals("DISTRICT_ALLOCATION")
                && !sourceType.equals("FACILITY_PROCUREMENT")
                && !sourceType.equals("DONATION")
                && !sourceType.equals("OTHER")) {
            throw new IllegalArgumentException(
                    "Invalid stock source type"
            );
        }

        if (HOSPITAL_ADMIN_ROLE.equals(user.getRoleId())
                && sourceType.equals("DISTRICT_ALLOCATION")) {
            throw new AccessDeniedException(
                    "District allocation receipts must be recorded by District Admin"
            );
        }

        // 7. Lock and retrieve existing batch, or create new batch
        if (shortageMonitoringService != null) {
            shortageMonitoringService.lockFacilityMedicine(
                    facilityId, request.getMedicineId());
        }

        MedicineInventory inventory = inventoryRepository
                .findBatchForUpdate(
                        facilityId,
                        request.getMedicineId(),
                        batchNumber
                )
                .orElse(null);

        int previousQuantity;

        if (inventory == null) {

            inventory = MedicineInventory.create(
                    facilityId,
                    request.getMedicineId(),
                    batchNumber,
                    request.getManufacturingDate(),
                    request.getExpiryDate(),
                    request.getQuantity(),
                    authenticatedUserId
            );

            previousQuantity = 0;

        } else {

            if (!inventory.getManufacturingDate()
                    .equals(request.getManufacturingDate())
                    || !inventory.getExpiryDate()
                    .equals(request.getExpiryDate())) {
                throw new IllegalArgumentException(
                        "Batch dates do not match the existing inventory batch"
                );
            }

            previousQuantity = inventory.getAvailableQuantity();

            inventory.receiveStock(request.getQuantity());
        }

        // 8. Save updated inventory
        MedicineInventory savedInventory =
                inventoryRepository.save(inventory);

        int newQuantity = savedInventory.getAvailableQuantity();

        // 9. Create STOCK_IN transaction

        String transactionPurpose =
                MedicineInventory.CLASSIFICATION_TEST.equals(
                        savedInventory.getInventoryClassification()
                )
                        ? MedicineStockTransaction.PURPOSE_TEST
                        : MedicineStockTransaction.PURPOSE_RECEIPT;

        MedicineStockTransaction transaction =
                MedicineStockTransaction.create(
                        savedInventory.getInventoryId(),
                        "STOCK_IN",
                        request.getQuantity(),
                        previousQuantity,
                        newQuantity,
                        sourceType,
                        request.getReferenceNumber(),
                        request.getRemarks(),
                        authenticatedUserId,
                        transactionPurpose,
                        null,
                        null
                );


        transaction.setMovementOrigin(
                MedicineStockTransaction.ORIGIN_RECEIPT
        );

        MedicineStockTransaction savedTransaction =
                transactionRepository.save(transaction);

        if (shortageMonitoringService != null) {
            transactionRepository.flush();
            shortageMonitoringService.evaluate(facilityId, request.getMedicineId());
        }

        // 10. Prepare response
        ReceiveStockResponse response = new ReceiveStockResponse();

        response.setInventoryId(savedInventory.getInventoryId());
        response.setFacilityId(savedInventory.getFacilityId());
        response.setMedicineId(savedInventory.getMedicineId());
        response.setBatchNumber(savedInventory.getBatchNumber());
        response.setManufacturingDate(savedInventory.getManufacturingDate());
        response.setExpiryDate(savedInventory.getExpiryDate());
        response.setReceivedQuantity(savedInventory.getReceivedQuantity());
        response.setAvailableQuantity(savedInventory.getAvailableQuantity());

        response.setTransactionId(savedTransaction.getTransactionId());
        response.setTransactionType(savedTransaction.getTransactionType());
        response.setSourceType(savedTransaction.getSourceType());
        response.setTransactionDate(savedTransaction.getTransactionDate());

        return response;
    }

    // =========================================================
    // STOCK ISSUANCE - FEFO
    // =========================================================

    @Transactional
    public List<IssueStockResponse> issueStock(
            IssueStockRequest request,
            UUID authenticatedUserId
    ) {

        // 1. Validate authenticated user
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "Inactive users cannot issue medicine stock"
            );
        }

        // 2. Determine facility access based on role
        UUID facilityId;

        if (DISTRICT_ADMIN_ROLE.equals(user.getRoleId())) {

            if (request.getFacilityId() == null) {
                throw new IllegalArgumentException(
                        "Facility ID is required for District Admin"
                );
            }

            facilityId = request.getFacilityId();

        } else if (HOSPITAL_ADMIN_ROLE.equals(user.getRoleId())) {

            if (user.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital Admin is not assigned to a facility"
                );
            }

            facilityId = user.getFacilityId();

        } else if (HOSPITAL_STAFF_ROLE.equals(user.getRoleId())) {

            if (!PHARMACIST_DESIGNATION.equals(user.getDesignationId())) {
                throw new AccessDeniedException(
                        "Only Pharmacists are authorized to issue medicine stock"
                );
            }

            if (user.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Pharmacist is not assigned to a facility"
                );
            }

            facilityId = user.getFacilityId();

        } else {
            throw new AccessDeniedException(
                    "You are not authorized to issue medicine stock"
            );
        }

        // 3. Validate request
        if (request.getMedicineId() == null) {
            throw new IllegalArgumentException(
                    "Medicine ID is required"
            );
        }

        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new IllegalArgumentException(
                    "Issue quantity must be greater than zero"
            );
        }

        // 4. Validate facility
        HealthcareFacility facility = facilityRepository.findById(facilityId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Healthcare facility not found"));

        if (!"ACTIVE".equalsIgnoreCase(facility.getStatus())) {
            throw new IllegalArgumentException(
                    "Medicine cannot be issued from an inactive facility"
            );
        }

        // 5. Validate medicine
        Medicine medicine = medicineRepository.findById(request.getMedicineId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Medicine not found"));

        if (!"ACTIVE".equalsIgnoreCase(medicine.getStatus())) {
            throw new IllegalArgumentException(
                    "Inactive medicines cannot be issued"
            );
        }

        // Serialize all stock changes for this facility-medicine pair before batch locks.
        if (shortageMonitoringService != null) {
            shortageMonitoringService.lockFacilityMedicine(
                    facilityId, request.getMedicineId());
        }

        // 6. Retrieve eligible batches in FEFO order
        LocalDate currentDate = LocalDate.now();

        List<MedicineInventory> batches =
                inventoryRepository.findAvailableBatchesForUpdate(
                        facilityId,
                        request.getMedicineId(),
                        currentDate
                );

        if (batches.isEmpty()) {
            throw new IllegalArgumentException(
                    "No eligible medicine stock is available"
            );
        }

        // 7. Check total available stock before deduction
        long totalAvailableStock = batches.stream()
                .mapToLong(MedicineInventory::getAvailableQuantity)
                .sum();

        int requestedQuantity = request.getQuantity();

        if (totalAvailableStock < requestedQuantity) {
            throw new IllegalArgumentException(
                    "Insufficient stock. Available quantity: "
                            + totalAvailableStock
                            + ", requested quantity: "
                            + requestedQuantity
            );
        }

        // 8. Issue stock batch by batch using FEFO
        int remainingQuantity = requestedQuantity;

        List<IssueStockResponse> responses = new ArrayList<>();

        for (MedicineInventory inventory : batches) {

            if (remainingQuantity <= 0) {
                break;
            }

            int previousQuantity = inventory.getAvailableQuantity();

            int issuedQuantity = Math.min(
                    previousQuantity,
                    remainingQuantity
            );

            inventory.deductStock(issuedQuantity);

            MedicineInventory savedInventory =
                    inventoryRepository.save(inventory);

            int newQuantity = savedInventory.getAvailableQuantity();

            // 9. Create STOCK_OUT transaction

            String transactionPurpose =
                    MedicineInventory.CLASSIFICATION_TEST.equals(
                            savedInventory.getInventoryClassification()
                    )
                            ? MedicineStockTransaction.PURPOSE_TEST
                            : MedicineStockTransaction.PURPOSE_CONSUMPTION;

            MedicineStockTransaction transaction =
                    MedicineStockTransaction.create(
                            savedInventory.getInventoryId(),
                            "STOCK_OUT",
                            issuedQuantity,
                            previousQuantity,
                            newQuantity,
                            null,
                            request.getReferenceNumber(),
                            request.getRemarks(),
                            authenticatedUserId,
                            transactionPurpose,
                            null,
                            null
                    );

            transaction.setMovementOrigin(
                    MedicineStockTransaction.ORIGIN_CONSUMPTION
            );

            MedicineStockTransaction savedTransaction =
                    transactionRepository.save(transaction);

            // 10. Prepare response
            IssueStockResponse response = new IssueStockResponse();

            response.setTransactionId(savedTransaction.getTransactionId());
            response.setInventoryId(savedInventory.getInventoryId());
            response.setFacilityId(savedInventory.getFacilityId());
            response.setMedicineId(savedInventory.getMedicineId());

            response.setBatchNumber(savedInventory.getBatchNumber());

            response.setIssuedQuantity(issuedQuantity);
            response.setPreviousQuantity(previousQuantity);
            response.setRemainingQuantity(newQuantity);

            response.setExpiryDate(savedInventory.getExpiryDate());

            response.setTransactionType(savedTransaction.getTransactionType());
            response.setReferenceNumber(savedTransaction.getReferenceNumber());
            response.setRemarks(savedTransaction.getRemarks());

            response.setPerformedBy(savedTransaction.getPerformedBy());
            response.setTransactionDate(savedTransaction.getTransactionDate());

            responses.add(response);

            remainingQuantity -= issuedQuantity;
        }

        if (shortageMonitoringService != null) {
            transactionRepository.flush();
            shortageMonitoringService.evaluate(facilityId, request.getMedicineId());
        }

        return responses;
    }
}
