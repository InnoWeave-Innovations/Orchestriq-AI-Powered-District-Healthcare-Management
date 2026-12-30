
package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.time.ZoneId;

@Entity
@Table(name = "medicine_stock_transactions", schema = "public")
public class MedicineStockTransaction {

    // Transaction purposes
    public static final String PURPOSE_RECEIPT = "RECEIPT";
    public static final String PURPOSE_CONSUMPTION = "CONSUMPTION";
    public static final String PURPOSE_TRANSFER = "TRANSFER";
    public static final String PURPOSE_ADJUSTMENT = "ADJUSTMENT";
    public static final String PURPOSE_EXPIRED_WRITE_OFF = "EXPIRED_WRITE_OFF";
    public static final String PURPOSE_TEST = "TEST";

    // Movement origins
    public static final String ORIGIN_RECEIPT = "RECEIPT";
    public static final String ORIGIN_CONSUMPTION = "CONSUMPTION";
    public static final String ORIGIN_TRANSFER = "TRANSFER";
    public static final String ORIGIN_ADJUSTMENT = "ADJUSTMENT";
    public static final String ORIGIN_EXPIRED_WRITE_OFF = "EXPIRED_WRITE_OFF";
    public static final String ORIGIN_REVERSAL = "REVERSAL";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "transaction_id", nullable = false, updatable = false)
    private UUID transactionId;

    @Column(name = "inventory_id", nullable = false)
    private UUID inventoryId;

    @Column(name = "transaction_type", nullable = false, length = 30)
    private String transactionType;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "previous_quantity", nullable = false)
    private Integer previousQuantity;

    @Column(name = "new_quantity", nullable = false)
    private Integer newQuantity;

    @Column(name = "ledger_sequence", insertable = false, updatable = false)
    private Long ledgerSequence;

    @Column(name = "source_type", length = 30)
    private String sourceType;

    @Column(name = "reference_number", length = 100)
    private String referenceNumber;

    @Column(name = "remarks", columnDefinition = "TEXT")
    private String remarks;

    @Column(name = "performed_by")
    private UUID performedBy;

    @Column(name = "movement_origin", nullable = false, length = 30)
    private String movementOrigin;

    @Column(name = "transaction_date", nullable = false)
    private OffsetDateTime transactionDate;

    @Column(name = "transaction_purpose", length = 30)
    private String transactionPurpose;

    @Column(
            name = "recorded_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private OffsetDateTime recordedAt;

    @Column(name = "reverses_transaction_id")
    private UUID reversesTransactionId;

    protected MedicineStockTransaction() {
    }

    // =========================================================
    // LEGACY FACTORY METHOD
    // =========================================================

    public static MedicineStockTransaction create(
            UUID inventoryId,
            String transactionType,
            Integer quantity,
            Integer previousQuantity,
            Integer newQuantity,
            String sourceType,
            String referenceNumber,
            String remarks,
            UUID performedBy
    ) {

        return create(
                inventoryId,
                transactionType,
                quantity,
                previousQuantity,
                newQuantity,
                sourceType,
                referenceNumber,
                remarks,
                performedBy,
                getDefaultPurpose(transactionType),
                null,
                null
        );
    }

    // =========================================================
    // PURPOSE-AWARE FACTORY METHOD
    // =========================================================

    public static MedicineStockTransaction create(
            UUID inventoryId,
            String transactionType,
            Integer quantity,
            Integer previousQuantity,
            Integer newQuantity,
            String sourceType,
            String referenceNumber,
            String remarks,
            UUID performedBy,
            String transactionPurpose,
            OffsetDateTime transactionDate,
            UUID reversesTransactionId
    ) {

        if (inventoryId == null) {
            throw new IllegalArgumentException("Inventory ID is required");
        }

        validateTransaction(
                transactionType,
                quantity,
                previousQuantity,
                newQuantity
        );

        validatePurpose(transactionPurpose);
        validateTransactionDate(transactionDate);

        MedicineStockTransaction transaction =
                new MedicineStockTransaction();

        transaction.inventoryId = inventoryId;
        transaction.transactionType = transactionType;
        transaction.quantity = quantity;
        transaction.previousQuantity = previousQuantity;
        transaction.newQuantity = newQuantity;
        transaction.sourceType = sourceType;
        transaction.referenceNumber = referenceNumber;
        transaction.remarks = remarks;
        transaction.performedBy = performedBy;
        transaction.transactionPurpose = transactionPurpose;
        transaction.transactionDate = transactionDate;
        transaction.reversesTransactionId = reversesTransactionId;

        return transaction;
    }

    // =========================================================
    // DEFAULT PURPOSE FOR LEGACY CALLERS
    // =========================================================

    private static String getDefaultPurpose(String transactionType) {

        if (transactionType == null) {
            throw new IllegalArgumentException(
                    "Transaction type is required"
            );
        }

        return switch (transactionType) {
            case "STOCK_IN" -> PURPOSE_RECEIPT;
            case "STOCK_OUT" -> PURPOSE_CONSUMPTION;
            case "ADJUSTMENT_IN", "ADJUSTMENT_OUT" -> PURPOSE_ADJUSTMENT;
            case "EXPIRED_WRITE_OFF" -> PURPOSE_EXPIRED_WRITE_OFF;

            default -> throw new IllegalArgumentException(
                    "Invalid transaction type"
            );
        };
    }

    // =========================================================
    // TRANSACTION VALIDATION
    // =========================================================

    private static void validateTransaction(
            String transactionType,
            Integer quantity,
            Integer previousQuantity,
            Integer newQuantity
    ) {

        if (transactionType == null || transactionType.isBlank()) {
            throw new IllegalArgumentException(
                    "Transaction type is required"
            );
        }

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Transaction quantity must be greater than zero"
            );
        }

        if (previousQuantity == null || previousQuantity < 0
                || newQuantity == null || newQuantity < 0) {
            throw new IllegalArgumentException(
                    "Transaction balances cannot be negative"
            );
        }

        switch (transactionType) {

            case "STOCK_IN", "ADJUSTMENT_IN" -> {

                int expectedQuantity;

                try {
                    expectedQuantity = Math.addExact(
                            previousQuantity,
                            quantity
                    );
                } catch (ArithmeticException exception) {
                    throw new IllegalArgumentException(
                            "Stock balance exceeds the supported quantity range"
                    );
                }

                if (newQuantity != expectedQuantity) {
                    throw new IllegalArgumentException(
                            "Invalid stock addition balance"
                    );
                }
            }

            case "STOCK_OUT", "ADJUSTMENT_OUT",
                 "EXPIRED_WRITE_OFF" -> {

                if (quantity > previousQuantity
                        || newQuantity != previousQuantity - quantity) {

                    throw new IllegalArgumentException(
                            "Invalid stock deduction balance"
                    );
                }
            }

            default -> throw new IllegalArgumentException(
                    "Invalid transaction type"
            );
        }
    }

    // =========================================================
    // PURPOSE VALIDATION
    // =========================================================

    private static void validatePurpose(String purpose) {

        if (purpose == null || purpose.isBlank()) {
            throw new IllegalArgumentException(
                    "Transaction purpose is required"
            );
        }

        if (purpose.length() > 30) {
            throw new IllegalArgumentException(
                    "Transaction purpose cannot exceed 30 characters"
            );
        }

        boolean validPurpose = switch (purpose) {
            case PURPOSE_RECEIPT,
                 PURPOSE_CONSUMPTION,
                 PURPOSE_TRANSFER,
                 PURPOSE_ADJUSTMENT,
                 PURPOSE_EXPIRED_WRITE_OFF,
                 PURPOSE_TEST -> true;

            default -> false;
        };

        if (!validPurpose) {
            throw new IllegalArgumentException(
                    "Invalid transaction purpose: " + purpose
            );
        }
    }

    // =========================================================
    // MOVEMENT ORIGIN VALIDATION
    // =========================================================

    private static void validateMovementOrigin(String origin) {

        if (origin == null || origin.isBlank()) {
            throw new IllegalArgumentException(
                    "Movement origin is required"
            );
        }

        if (origin.length() > 30) {
            throw new IllegalArgumentException(
                    "Movement origin cannot exceed 30 characters"
            );
        }

        boolean validOrigin = switch (origin) {
            case ORIGIN_RECEIPT,
                 ORIGIN_CONSUMPTION,
                 ORIGIN_TRANSFER,
                 ORIGIN_ADJUSTMENT,
                 ORIGIN_EXPIRED_WRITE_OFF,
                 ORIGIN_REVERSAL -> true;

            default -> false;
        };

        if (!validOrigin) {
            throw new IllegalArgumentException(
                    "Invalid movement origin: " + origin
            );
        }
    }

    // =========================================================
    // CROSS-FIELD BUSINESS VALIDATION
    // =========================================================

    private void validateTransactionSemantics() {

        validatePurpose(transactionPurpose);
        validateMovementOrigin(movementOrigin);

        boolean validCombination = switch (movementOrigin) {

            case ORIGIN_RECEIPT ->
                    "STOCK_IN".equals(transactionType)
                            && (PURPOSE_RECEIPT.equals(transactionPurpose)
                            || PURPOSE_TEST.equals(transactionPurpose));

            case ORIGIN_CONSUMPTION ->
                    "STOCK_OUT".equals(transactionType)
                            && (PURPOSE_CONSUMPTION.equals(transactionPurpose)
                            || PURPOSE_TEST.equals(transactionPurpose));

            case ORIGIN_TRANSFER ->
                    ("STOCK_IN".equals(transactionType)
                            || "STOCK_OUT".equals(transactionType))
                            && (PURPOSE_TRANSFER.equals(transactionPurpose)
                            || PURPOSE_TEST.equals(transactionPurpose));

            case ORIGIN_ADJUSTMENT ->
                    ("ADJUSTMENT_IN".equals(transactionType)
                            || "ADJUSTMENT_OUT".equals(transactionType))
                            && (PURPOSE_ADJUSTMENT.equals(transactionPurpose)
                            || PURPOSE_TEST.equals(transactionPurpose));

            case ORIGIN_EXPIRED_WRITE_OFF ->
                    "EXPIRED_WRITE_OFF".equals(transactionType)
                            && PURPOSE_EXPIRED_WRITE_OFF.equals(transactionPurpose);

            case ORIGIN_REVERSAL ->
                    isValidReversalCombination();

            default -> false;
        };

        if (!validCombination) {
            throw new IllegalArgumentException(
                    "Invalid transaction type, purpose and movement origin combination"
            );
        }

        if (ORIGIN_REVERSAL.equals(movementOrigin)
                && reversesTransactionId == null) {
            throw new IllegalArgumentException(
                    "A reversal must reference its original transaction"
            );
        }

        if (!ORIGIN_REVERSAL.equals(movementOrigin)
                && reversesTransactionId != null) {
            throw new IllegalArgumentException(
                    "Only reversal transactions may reference an original transaction"
            );
        }
    }

    private boolean isValidReversalCombination() {

        if (reversesTransactionId == null) {
            return false;
        }

        if (PURPOSE_TRANSFER.equals(transactionPurpose)
                || PURPOSE_EXPIRED_WRITE_OFF.equals(transactionPurpose)) {
            return false;
        }

        return switch (transactionType) {
            case "STOCK_IN", "STOCK_OUT",
                 "ADJUSTMENT_IN", "ADJUSTMENT_OUT" -> true;

            default -> false;
        };
    }

    // =========================================================
    // TRANSACTION DATE VALIDATION
    // =========================================================

    private static void validateTransactionDate(
            OffsetDateTime transactionDate
    ) {

        if (transactionDate == null) {
            return;
        }

        OffsetDateTime currentTime =
                OffsetDateTime.now(ZoneId.of("Asia/Kolkata"));

        if (transactionDate.isAfter(currentTime)) {
            throw new IllegalArgumentException(
                    "Future transaction dates are not allowed"
            );
        }
    }

    // =========================================================
    // JPA LIFECYCLE
    // =========================================================

    @PrePersist
    protected void onCreate() {

        if (transactionDate == null) {
            transactionDate = OffsetDateTime.now();
        }

        validateTransactionSemantics();
    }

    // =========================================================
    // GETTERS
    // =========================================================

    public UUID getTransactionId() {
        return transactionId;
    }

    public UUID getInventoryId() {
        return inventoryId;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public Long getLedgerSequence() {
        return ledgerSequence;
    }

    public String getMovementOrigin() {
        return movementOrigin;
    }

    public void setMovementOrigin(String movementOrigin) {
        validateMovementOrigin(movementOrigin);
        this.movementOrigin = movementOrigin;
    }

    public Integer getPreviousQuantity() {
        return previousQuantity;
    }

    public Integer getNewQuantity() {
        return newQuantity;
    }

    public String getSourceType() {
        return sourceType;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public String getRemarks() {
        return remarks;
    }

    public UUID getPerformedBy() {
        return performedBy;
    }

    public OffsetDateTime getTransactionDate() {
        return transactionDate;
    }

    public String getTransactionPurpose() {
        return transactionPurpose;
    }

    public OffsetDateTime getRecordedAt() {
        return recordedAt;
    }

    public UUID getReversesTransactionId() {
        return reversesTransactionId;
    }
}
