
package com.orchestriq.backend.service;
import java.util.List;
import java.time.OffsetDateTime;
import java.time.ZoneId;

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

import java.util.UUID;

@Service
public class MedicineStockTransactionReversalService {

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

    public MedicineStockTransactionReversalService(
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
    public MedicineStockTransactionReversalService(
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
    public MedicineStockTransaction reverseTransaction(
            UUID originalTransactionId,
            UUID authenticatedUserId,
            String reason
    ) {

        // 1. Validate request
        if (originalTransactionId == null) {
            throw new IllegalArgumentException(
                    "Original transaction ID is required"
            );
        }

        if (authenticatedUserId == null) {
            throw new AccessDeniedException(
                    "Authenticated user is required"
            );
        }

        String validatedReason = reason == null ? "" : reason.trim();

        if (validatedReason.isBlank() || validatedReason.length() > 500) {
            throw new IllegalArgumentException(
                    "A valid reversal reason is required"
            );
        }

        // 2. Validate authenticated user
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "Inactive users cannot reverse stock transactions"
            );
        }

        UUID assignedFacilityId = null;

        if (DISTRICT_ADMIN_ROLE.equals(user.getRoleId())) {

            // District Admin can reverse transactions at any active facility.

        } else if (HOSPITAL_ADMIN_ROLE.equals(user.getRoleId())) {

            assignedFacilityId = user.getFacilityId();

        } else if (HOSPITAL_STAFF_ROLE.equals(user.getRoleId())) {

            if (!PHARMACIST_DESIGNATION.equals(user.getDesignationId())) {
                throw new AccessDeniedException(
                        "Only Pharmacists can reverse stock transactions"
                );
            }

            assignedFacilityId = user.getFacilityId();

        } else {
            throw new AccessDeniedException(
                    "You are not authorized to reverse stock transactions"
            );
        }

        if (!DISTRICT_ADMIN_ROLE.equals(user.getRoleId())
                && assignedFacilityId == null) {
            throw new AccessDeniedException(
                    "User is not assigned to a facility"
            );
        }

        // 3. Retrieve original transaction
        MedicineStockTransaction original = transactionRepository
                .findById(originalTransactionId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Original stock transaction not found"
                        ));

        if (original.getReversesTransactionId() != null) {
            throw new IllegalArgumentException(
                    "A reversal transaction cannot itself be reversed"
            );
        }

        // 4. Validate original movement origin.

        String originalOrigin = original.getMovementOrigin();

        if (originalOrigin == null || originalOrigin.isBlank()) {
            throw new IllegalArgumentException(
                    "Original transaction movement origin is missing"
            );
        }

// Transfer reversals require coordinated handling of both batches.
// This also blocks TEST transfers.
        if (MedicineStockTransaction.ORIGIN_TRANSFER.equals(originalOrigin)) {
            throw new IllegalArgumentException(
                    "Transfer transactions must be reversed through "
                            + "a coordinated transfer reversal workflow"
            );
        }

        // Read immutable pair identifiers and lock settings before inventory.
// The extra lookup is required only when real-time monitoring is enabled.
        if (shortageMonitoringService != null) {

            MedicineInventory inventoryReference = inventoryRepository
                    .findById(original.getInventoryId())
                    .orElseThrow(() ->
                            new EntityNotFoundException("Inventory batch not found"));

            shortageMonitoringService.lockFacilityMedicine(
                    inventoryReference.getFacilityId(),
                    inventoryReference.getMedicineId()
            );
        }

        // 4. Lock the affected inventory batch
        MedicineInventory inventory = inventoryRepository
                .findByIdForUpdate(original.getInventoryId())
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Inventory batch not found"
                        ));

        // 5. Validate facility authorization
        if (assignedFacilityId != null
                && !assignedFacilityId.equals(inventory.getFacilityId())) {
            throw new AccessDeniedException(
                    "You cannot reverse transactions belonging "
                            + "to another facility"
            );
        }

        // Verify the stock balance chain in database posting order.
        validatePostingLedger(inventory);

        // 6. Check for an existing reversal AFTER acquiring the lock
        if (transactionRepository.existsByReversesTransactionId(
                originalTransactionId)) {
            throw new IllegalArgumentException(
                    "This transaction has already been reversed"
            );
        }

        // 7. Validate facility
        HealthcareFacility facility = facilityRepository
                .findById(inventory.getFacilityId())
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Healthcare facility not found"
                        ));

        if (!"ACTIVE".equalsIgnoreCase(facility.getStatus())) {
            throw new IllegalArgumentException(
                    "Transactions cannot be reversed at an inactive facility"
            );
        }

        // 8. Validate medicine
        Medicine medicine = medicineRepository
                .findById(inventory.getMedicineId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Medicine not found"));

        if (!"ACTIVE".equalsIgnoreCase(medicine.getStatus())) {
            throw new IllegalArgumentException(
                    "Transactions for inactive medicines cannot be reversed"
            );
        }

        // 9. Validate inventory classification and original purpose
        String originalPurpose = original.getTransactionPurpose();

        if (originalPurpose == null || originalPurpose.isBlank()) {
            throw new IllegalArgumentException(
                    "Original transaction purpose is missing"
            );
        }

        // Validate both operational and TEST receipts.
        // Receipt identification must use movement origin, not purpose.
        if (MedicineStockTransaction.ORIGIN_RECEIPT.equals(originalOrigin)) {

            validateReceiptReversal(original, inventory);
        }

        boolean testInventory =
                MedicineInventory.CLASSIFICATION_TEST.equals(
                        inventory.getInventoryClassification()
                );

        if (testInventory
                && !MedicineStockTransaction.PURPOSE_TEST.equals(
                originalPurpose)) {
            throw new IllegalArgumentException(
                    "TEST inventory must have TEST transactions"
            );
        }

        if (!testInventory
                && MedicineStockTransaction.PURPOSE_TEST.equals(
                originalPurpose)) {
            throw new IllegalArgumentException(
                    "TEST transactions cannot be reversed "
                            + "against operational inventory"
            );
        }

        // 10. Determine opposite transaction type
        String reversalType = getOppositeTransactionType(
                original.getTransactionType()
        );

        int quantity = original.getQuantity();
        int previousQuantity = inventory.getAvailableQuantity();

        // 11. Apply the opposite stock movement
        // 11. Apply the opposite stock movement
        switch (original.getTransactionType()) {

            case "STOCK_IN" -> inventory.deductStock(quantity);

            case "STOCK_OUT" -> {
                if (inventory.getExpiryDate() == null
                        || inventory.getExpiryDate().isBefore(
                        java.time.LocalDate.now(
                                java.time.ZoneId.of("Asia/Kolkata")
                        ))) {

                    throw new IllegalArgumentException(
                            "Consumption reversal is not allowed because "
                                    + "the inventory batch is expired or has "
                                    + "no valid expiry date"
                    );
                }

                inventory.adjustStockIn(quantity);
            }

            case "ADJUSTMENT_IN" -> inventory.adjustStockOut(quantity);

            case "ADJUSTMENT_OUT" -> inventory.adjustStockIn(quantity);

            default -> throw new IllegalArgumentException(
                    "Unsupported original transaction type"
            );
        }

        // 12. Save the updated inventory
        MedicineInventory savedInventory =
                inventoryRepository.saveAndFlush(inventory);

        int newQuantity = savedInventory.getAvailableQuantity();

        // 13. Create a new immutable reversal transaction
        String reversalRemarks =
                "Reversal of transaction "
                        + originalTransactionId
                        + " | Reason: "
                        + validatedReason;

        MedicineStockTransaction reversal =
                MedicineStockTransaction.create(
                        savedInventory.getInventoryId(),
                        reversalType,
                        quantity,
                        previousQuantity,
                        newQuantity,
                        null,
                        original.getReferenceNumber(),
                        reversalRemarks,
                        authenticatedUserId,
                        originalPurpose,
                        OffsetDateTime.now(ZoneId.of("Asia/Kolkata")),
                        originalTransactionId
                );

        reversal.setMovementOrigin(
                MedicineStockTransaction.ORIGIN_REVERSAL
        );

        MedicineStockTransaction savedReversal = transactionRepository.saveAndFlush(reversal);
        if (shortageMonitoringService != null) {
            shortageMonitoringService.evaluate(
                    savedInventory.getFacilityId(), savedInventory.getMedicineId());
        }
        return savedReversal;
    }

    private String getOppositeTransactionType(String originalType) {

        return switch (originalType) {

            case "STOCK_IN" -> "STOCK_OUT";

            case "STOCK_OUT" -> "STOCK_IN";

            case "ADJUSTMENT_IN" -> "ADJUSTMENT_OUT";

            case "ADJUSTMENT_OUT" -> "ADJUSTMENT_IN";

            case "EXPIRED_WRITE_OFF" -> throw new IllegalArgumentException(
                    "Expired write-off transactions cannot be reversed "
                            + "into usable inventory"
            );

            default -> throw new IllegalArgumentException(
                    "This transaction type cannot be reversed"
            );
        };
    }

    private void validateReceiptReversal(
            MedicineStockTransaction original,
            MedicineInventory inventory
    ) {

        List<MedicineStockTransaction> transactions =
                transactionRepository
                        .findByInventoryIdOrderByLedgerSequenceAsc(
                                inventory.getInventoryId()
                        );

        Long originalSequence = original.getLedgerSequence();

        if (originalSequence == null) {
            throw new IllegalStateException(
                    "Cannot verify receipt provenance: ledger sequence is missing"
            );
        }

        boolean hasLaterStockReduction = transactions.stream()
                .filter(transaction ->
                        transaction.getLedgerSequence() != null
                                && transaction.getLedgerSequence() > originalSequence
                )
                .anyMatch(transaction ->
                        "STOCK_OUT".equals(transaction.getTransactionType())
                                || "ADJUSTMENT_OUT".equals(
                                transaction.getTransactionType()
                        )
                                || "EXPIRED_WRITE_OFF".equals(
                                transaction.getTransactionType()
                        )
                );

        if (hasLaterStockReduction) {
            throw new IllegalArgumentException(
                    "Receipt reversal is not allowed because subsequent "
                            + "stock reductions prevent reliable identification "
                            + "of the original received quantity"
            );
        }

        if (inventory.getAvailableQuantity() < original.getQuantity()) {
            throw new IllegalArgumentException(
                    "Insufficient available stock to reverse this receipt"
            );
        }
    }


    private void validatePostingLedger(
            MedicineInventory inventory
    ) {

        List<MedicineStockTransaction> transactions =
                transactionRepository
                        .findByInventoryIdOrderByLedgerSequenceAsc(
                                inventory.getInventoryId()
                        );

        if (transactions.isEmpty()) {
            throw new IllegalStateException(
                    "No transaction history exists for this inventory batch"
            );
        }

        Integer expectedPreviousQuantity = null;
        Long previousSequence = null;

        for (MedicineStockTransaction transaction : transactions) {

            if (transaction.getLedgerSequence() == null
                    || transaction.getPreviousQuantity() == null
                    || transaction.getNewQuantity() == null
                    || transaction.getQuantity() == null) {

                throw new IllegalStateException(
                        "Transaction history contains incomplete ledger data"
                );
            }

            if (previousSequence != null
                    && transaction.getLedgerSequence() <= previousSequence) {

                throw new IllegalStateException(
                        "Duplicate or invalid ledger sequence detected"
                );
            }

            if (expectedPreviousQuantity != null
                    && !expectedPreviousQuantity.equals(
                    transaction.getPreviousQuantity())) {

                throw new IllegalStateException(
                        "Ledger balance mismatch detected at transaction "
                                + transaction.getTransactionId()
                );
            }

            expectedPreviousQuantity = transaction.getNewQuantity();
            previousSequence = transaction.getLedgerSequence();
        }

        if (!expectedPreviousQuantity.equals(
                inventory.getAvailableQuantity())) {

            throw new IllegalStateException(
                    "Current inventory balance does not match "
                            + "the recorded transaction posting sequence"
            );
        }
    }
}
