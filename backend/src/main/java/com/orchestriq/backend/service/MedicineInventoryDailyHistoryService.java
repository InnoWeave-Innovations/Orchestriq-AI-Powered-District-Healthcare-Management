
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineInventoryDailyHistory;
import com.orchestriq.backend.entity.MedicineStockTransaction;
import com.orchestriq.backend.repository.MedicineInventoryDailyHistoryRepository;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineStockTransactionRepository;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class MedicineInventoryDailyHistoryService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    private final MedicineInventoryRepository inventoryRepository;
    private final MedicineStockTransactionRepository transactionRepository;
    private final MedicineInventoryDailyHistoryRepository historyRepository;

    public MedicineInventoryDailyHistoryService(
            MedicineInventoryRepository inventoryRepository,
            MedicineStockTransactionRepository transactionRepository,
            MedicineInventoryDailyHistoryRepository historyRepository) {

        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
        this.historyRepository = historyRepository;
    }

    // =========================================================
    // REBUILD DAILY HISTORY FOR ONE INVENTORY BATCH
    // =========================================================

    @Transactional
    public int rebuildInventoryHistory(UUID inventoryId) {

        if (inventoryId == null) {
            throw new IllegalArgumentException(
                    "Inventory ID is required"
            );
        }

        MedicineInventory inventory =
                inventoryRepository.findByIdForUpdate(inventoryId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Inventory batch not found: " + inventoryId
                        ));

        validateInventory(inventory);

        List<MedicineStockTransaction> transactions =
                transactionRepository
                        .findByInventoryIdOrderByLedgerSequenceAsc(
                                inventoryId
                        );

        if (transactions.isEmpty()) {
            throw new IllegalStateException(
                    "Cannot reconstruct history because this inventory "
                            + "has no stock transaction ledger"
            );
        }

        validatePostingLedger(inventory, transactions);

        List<MedicineStockTransaction> chronologicalTransactions =
                new ArrayList<>(transactions);

        chronologicalTransactions.sort(
                Comparator
                        .comparing((MedicineStockTransaction transaction) ->
                                transaction.getTransactionDate().toInstant())
                        .thenComparing(
                                MedicineStockTransaction::getLedgerSequence
                        )
        );

        LocalDate firstTransactionDate =
                chronologicalTransactions.get(0)
                        .getTransactionDate()
                        .atZoneSameInstant(BUSINESS_ZONE)
                        .toLocalDate();

        LocalDate inventoryCreationDate =
                inventory.getCreatedAt()
                        .atZoneSameInstant(BUSINESS_ZONE)
                        .toLocalDate();

        // Backdated transactions may predate the inventory row's
        // creation timestamp. Include the earliest effective date.
        LocalDate startDate =
                firstTransactionDate.isBefore(inventoryCreationDate)
                        ? firstTransactionDate
                        : inventoryCreationDate;

        LocalDate endDate = LocalDate.now(BUSINESS_ZONE);

        if (startDate.isAfter(endDate)) {
            throw new IllegalStateException(
                    "History start date cannot be in the future"
            );
        }

        validateTransactionDates(
                chronologicalTransactions,
                endDate
        );

        Map<LocalDate, List<MedicineStockTransaction>> dailyTransactions =
                groupTransactionsByDate(chronologicalTransactions);

        List<MedicineInventoryDailyHistory> historyRecords =
                reconstructDailyBalances(
                        inventory,
                        startDate,
                        endDate,
                        dailyTransactions
                );

        // Delete and insert happen inside the same transaction.
        // Any failure rolls back the entire replacement.
        historyRepository
                .deleteByInventoryIdAndHistoryDateGreaterThanEqual(
                        inventoryId,
                        startDate
                );

        historyRepository.saveAllAndFlush(historyRecords);

        return historyRecords.size();
    }

    // =========================================================
    // INVENTORY VALIDATION
    // =========================================================

    private void validateInventory(MedicineInventory inventory) {

        if (inventory.getInventoryId() == null
                || inventory.getCreatedAt() == null
                || inventory.getExpiryDate() == null
                || inventory.getAvailableQuantity() == null
                || inventory.getInventoryClassification() == null) {

            throw new IllegalStateException(
                    "Inventory contains incomplete historical data"
            );
        }

        String classification =
                inventory.getInventoryClassification();

        if (!MedicineInventory.CLASSIFICATION_OPERATIONAL.equals(
                classification)
                && !MedicineInventory.CLASSIFICATION_TEST.equals(
                classification)) {

            throw new IllegalStateException(
                    "Invalid inventory classification"
            );
        }

        if (inventory.getAvailableQuantity() < 0) {
            throw new IllegalStateException(
                    "Current inventory quantity cannot be negative"
            );
        }
    }

    // =========================================================
    // POSTING LEDGER VALIDATION
    // =========================================================

    private void validatePostingLedger(
            MedicineInventory inventory,
            List<MedicineStockTransaction> transactions) {

        long expectedBalance = 0L;
        Long previousSequence = null;

        for (MedicineStockTransaction transaction : transactions) {

            if (transaction.getTransactionId() == null
                    || transaction.getLedgerSequence() == null
                    || transaction.getQuantity() == null
                    || transaction.getPreviousQuantity() == null
                    || transaction.getNewQuantity() == null
                    || transaction.getTransactionDate() == null
                    || transaction.getTransactionType() == null
                    || transaction.getMovementOrigin() == null
                    || transaction.getTransactionPurpose() == null) {

                throw new IllegalStateException(
                        "Transaction ledger contains incomplete data"
                );
            }

            if (transaction.getQuantity() <= 0
                    || transaction.getPreviousQuantity() < 0
                    || transaction.getNewQuantity() < 0) {

                throw new IllegalStateException(
                        "Transaction contains invalid quantities"
                );
            }

            long sequence = transaction.getLedgerSequence();

            if (previousSequence != null
                    && sequence <= previousSequence) {

                throw new IllegalStateException(
                        "Transaction posting sequence is inconsistent"
                );
            }

            previousSequence = sequence;

            long previousQuantity =
                    transaction.getPreviousQuantity();

            long newQuantity =
                    transaction.getNewQuantity();

            if (previousQuantity != expectedBalance) {
                throw new IllegalStateException(
                        "Posting balance chain is broken at sequence "
                                + sequence
                );
            }

            long calculatedBalance = calculateBalance(
                    previousQuantity,
                    transaction
            );

            if (calculatedBalance != newQuantity) {
                throw new IllegalStateException(
                        "Transaction balance arithmetic is invalid "
                                + "at sequence " + sequence
                );
            }

            validateMovementSemantics(inventory, transaction);

            expectedBalance = newQuantity;
        }
        validateReversalRelationships(transactions);
        if (transactions.get(0).getPreviousQuantity() != 0) {
            throw new IllegalStateException(
                    "Historical opening balance is unknown. "
                            + "The first posted transaction does not "
                            + "start from zero."
            );
        }

        if (expectedBalance != inventory.getAvailableQuantity()) {
            throw new IllegalStateException(
                    "Transaction ledger does not reconcile with "
                            + "current inventory quantity"
            );
        }
    }

    private void validateReversalRelationships(
            List<MedicineStockTransaction> transactions) {

        Map<UUID, MedicineStockTransaction> transactionsById =
                new HashMap<>();

        for (MedicineStockTransaction transaction : transactions) {
            transactionsById.put(
                    transaction.getTransactionId(),
                    transaction
            );
        }

        Set<UUID> reversedTransactionIds = new HashSet<>();

        for (MedicineStockTransaction reversal : transactions) {

            boolean isReversal =
                    MedicineStockTransaction.ORIGIN_REVERSAL.equals(
                            reversal.getMovementOrigin()
                    );

            if (!isReversal) {
                if (reversal.getReversesTransactionId() != null) {
                    throw new IllegalStateException(
                            "Non-reversal transaction contains a reversal reference"
                    );
                }

                continue;
            }

            UUID originalId = reversal.getReversesTransactionId();

            if (originalId == null) {
                throw new IllegalStateException(
                        "Reversal transaction has no original reference"
                );
            }

            MedicineStockTransaction original =
                    transactionsById.get(originalId);

            if (original == null) {
                throw new IllegalStateException(
                        "Reversal references a transaction that does not "
                                + "exist in this inventory ledger: " + originalId
                );
            }

            if (MedicineStockTransaction.ORIGIN_REVERSAL.equals(
                    original.getMovementOrigin())) {

                throw new IllegalStateException(
                        "A reversal cannot reverse another reversal"
                );
            }

            String originalOrigin = original.getMovementOrigin();

            if (MedicineStockTransaction.ORIGIN_TRANSFER.equals(originalOrigin)
                    || MedicineStockTransaction.ORIGIN_EXPIRED_WRITE_OFF
                    .equals(originalOrigin)) {

                throw new IllegalStateException(
                        "This movement origin cannot be reversed"
                );
            }

            if (!reversedTransactionIds.add(originalId)) {
                throw new IllegalStateException(
                        "Original transaction has been reversed more than once"
                );
            }

            if (original.getReversesTransactionId() != null) {
                throw new IllegalStateException(
                        "Original transaction is itself a reversal"
                );
            }

            if (reversal.getLedgerSequence()
                    <= original.getLedgerSequence()) {

                throw new IllegalStateException(
                        "Reversal must be posted after its original transaction"
                );
            }

            if (!original.getQuantity().equals(reversal.getQuantity())) {
                throw new IllegalStateException(
                        "Reversal quantity does not match the original transaction"
                );
            }

            if (!original.getTransactionPurpose().equals(
                    reversal.getTransactionPurpose())) {

                throw new IllegalStateException(
                        "Reversal purpose does not match the original transaction"
                );
            }

            String expectedType = getOppositeTransactionType(
                    original.getTransactionType()
            );

            if (!expectedType.equals(reversal.getTransactionType())) {
                throw new IllegalStateException(
                        "Reversal transaction type is not opposite to "
                                + "the original transaction type"
                );
            }
        }
    }

    private String getOppositeTransactionType(String originalType) {

        return switch (originalType) {

            case "STOCK_IN" -> "STOCK_OUT";

            case "STOCK_OUT" -> "STOCK_IN";

            case "ADJUSTMENT_IN" -> "ADJUSTMENT_OUT";

            case "ADJUSTMENT_OUT" -> "ADJUSTMENT_IN";

            default -> throw new IllegalStateException(
                    "Unsupported original transaction type for reversal: "
                            + originalType
            );
        };
    }

    private long calculateBalance(
            long previousBalance,
            MedicineStockTransaction transaction) {

        long quantity = transaction.getQuantity();

        return switch (transaction.getTransactionType()) {

            case "STOCK_IN", "ADJUSTMENT_IN" ->
                    Math.addExact(previousBalance, quantity);

            case "STOCK_OUT", "ADJUSTMENT_OUT",
                 "EXPIRED_WRITE_OFF" -> {

                if (quantity > previousBalance) {
                    throw new IllegalStateException(
                            "Transaction creates a negative stock balance"
                    );
                }

                yield previousBalance - quantity;
            }

            default -> throw new IllegalStateException(
                    "Unsupported transaction type: "
                            + transaction.getTransactionType()
            );
        };
    }

    // =========================================================
    // MOVEMENT SEMANTICS AND CLASSIFICATION VALIDATION
    // =========================================================

    private void validateMovementSemantics(
            MedicineInventory inventory,
            MedicineStockTransaction transaction) {

        String type = transaction.getTransactionType();
        String purpose = transaction.getTransactionPurpose();
        String origin = transaction.getMovementOrigin();

        boolean testInventory =
                MedicineInventory.CLASSIFICATION_TEST.equals(
                        inventory.getInventoryClassification()
                );

        if (testInventory) {

            // TEST movements retain TEST purpose, except expired
            // write-offs which have their own mandatory purpose.
            if (!MedicineStockTransaction.PURPOSE_TEST.equals(purpose)
                    && !(MedicineStockTransaction.ORIGIN_EXPIRED_WRITE_OFF
                    .equals(origin)
                    && MedicineStockTransaction.PURPOSE_EXPIRED_WRITE_OFF
                    .equals(purpose))) {

                throw new IllegalStateException(
                        "TEST inventory contains a non-TEST movement"
                );
            }

        } else if (MedicineStockTransaction.PURPOSE_TEST.equals(purpose)) {

            throw new IllegalStateException(
                    "OPERATIONAL inventory contains a TEST movement"
            );
        }

        switch (origin) {

            case MedicineStockTransaction.ORIGIN_RECEIPT -> {

                requireType(type, "STOCK_IN");

                requirePurpose(
                        purpose,
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.PURPOSE_TEST
                );
            }

            case MedicineStockTransaction.ORIGIN_CONSUMPTION -> {

                requireType(type, "STOCK_OUT");

                requirePurpose(
                        purpose,
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.PURPOSE_TEST
                );
            }

            case MedicineStockTransaction.ORIGIN_TRANSFER -> {

                requireOneOf(
                        type,
                        "STOCK_IN",
                        "STOCK_OUT"
                );

                requirePurpose(
                        purpose,
                        MedicineStockTransaction.PURPOSE_TRANSFER,
                        MedicineStockTransaction.PURPOSE_TEST
                );
            }

            case MedicineStockTransaction.ORIGIN_ADJUSTMENT -> {

                requireOneOf(
                        type,
                        "ADJUSTMENT_IN",
                        "ADJUSTMENT_OUT"
                );

                requirePurpose(
                        purpose,
                        MedicineStockTransaction.PURPOSE_ADJUSTMENT,
                        MedicineStockTransaction.PURPOSE_TEST
                );
            }

            case MedicineStockTransaction.ORIGIN_EXPIRED_WRITE_OFF -> {

                requireType(type, "EXPIRED_WRITE_OFF");

                requireType(
                        purpose,
                        MedicineStockTransaction.PURPOSE_EXPIRED_WRITE_OFF
                );
            }

            case MedicineStockTransaction.ORIGIN_REVERSAL -> {

                if (transaction.getReversesTransactionId() == null) {
                    throw new IllegalStateException(
                            "Reversal transaction has no original reference"
                    );
                }

                requireOneOf(
                        type,
                        "STOCK_IN",
                        "STOCK_OUT",
                        "ADJUSTMENT_IN",
                        "ADJUSTMENT_OUT"
                );

                if (MedicineStockTransaction.PURPOSE_TRANSFER.equals(purpose)
                        || MedicineStockTransaction.PURPOSE_EXPIRED_WRITE_OFF
                        .equals(purpose)) {

                    throw new IllegalStateException(
                            "Unsupported reversal purpose"
                    );
                }

                if (!MedicineStockTransaction.PURPOSE_RECEIPT.equals(purpose)
                        && !MedicineStockTransaction.PURPOSE_CONSUMPTION
                        .equals(purpose)
                        && !MedicineStockTransaction.PURPOSE_ADJUSTMENT
                        .equals(purpose)
                        && !MedicineStockTransaction.PURPOSE_TEST
                        .equals(purpose)) {

                    throw new IllegalStateException(
                            "Invalid reversal transaction purpose"
                    );
                }
            }

            default -> throw new IllegalStateException(
                    "Unsupported movement origin: " + origin
            );
        }
    }

    private void requireType(
            String actual,
            String expected) {

        if (!expected.equals(actual)) {
            throw new IllegalStateException(
                    "Transaction type does not match movement origin"
            );
        }
    }

    private void requireOneOf(
            String actual,
            String... allowedValues) {

        for (String allowed : allowedValues) {
            if (allowed.equals(actual)) {
                return;
            }
        }

        throw new IllegalStateException(
                "Invalid transaction type for movement origin"
        );
    }

    private void requirePurpose(
            String actual,
            String first,
            String second) {

        if (!first.equals(actual) && !second.equals(actual)) {
            throw new IllegalStateException(
                    "Transaction purpose does not match movement origin"
            );
        }
    }

    // =========================================================
    // TRANSACTION DATE VALIDATION
    // =========================================================

    private void validateTransactionDates(
            List<MedicineStockTransaction> transactions,
            LocalDate endDate) {

        OffsetDateTime now =
                OffsetDateTime.now(BUSINESS_ZONE);

        for (MedicineStockTransaction transaction : transactions) {

            OffsetDateTime transactionDate =
                    transaction.getTransactionDate();

            if (transactionDate.isAfter(now)) {
                throw new IllegalStateException(
                        "Future-dated transaction found: "
                                + transaction.getTransactionId()
                );
            }

            LocalDate businessDate =
                    transactionDate
                            .atZoneSameInstant(BUSINESS_ZONE)
                            .toLocalDate();

            if (businessDate.isAfter(endDate)) {
                throw new IllegalStateException(
                        "Transaction date is after the analysis date"
                );
            }
        }
    }

    // =========================================================
    // GROUP TRANSACTIONS BY BUSINESS DATE
    // =========================================================

    private Map<LocalDate, List<MedicineStockTransaction>>
    groupTransactionsByDate(
            List<MedicineStockTransaction> transactions) {

        Map<LocalDate, List<MedicineStockTransaction>> grouped =
                new TreeMap<>();

        for (MedicineStockTransaction transaction : transactions) {

            LocalDate date =
                    transaction.getTransactionDate()
                            .atZoneSameInstant(BUSINESS_ZONE)
                            .toLocalDate();

            grouped.computeIfAbsent(
                    date,
                    ignored -> new ArrayList<>()
            ).add(transaction);
        }

        // Transactions are already sorted by effective timestamp
        // and ledger sequence before grouping.
        return grouped;
    }

    // =========================================================
    // DAILY EVENT-BY-EVENT RECONSTRUCTION
    // =========================================================

    private List<MedicineInventoryDailyHistory> reconstructDailyBalances(
            MedicineInventory inventory,
            LocalDate startDate,
            LocalDate endDate,
            Map<LocalDate, List<MedicineStockTransaction>> dailyTransactions) {

        List<MedicineInventoryDailyHistory> records =
                new ArrayList<>();

        long runningBalance = 0L;

        for (LocalDate date = startDate;
             !date.isAfter(endDate);
             date = date.plusDays(1)) {

            long openingBalance = runningBalance;
            long peakBalance = runningBalance;

            DailyMovement movement = new DailyMovement();

            List<MedicineStockTransaction> dayTransactions =
                    dailyTransactions.getOrDefault(
                            date,
                            List.of()
                    );

            // Replay every movement individually in effective
            // timestamp order. Never aggregate before balance checks.
            for (MedicineStockTransaction transaction : dayTransactions) {

                recordMovement(
                        inventory,
                        movement,
                        transaction
                );

                runningBalance = applyMovement(
                        runningBalance,
                        transaction
                );

                peakBalance = Math.max(
                        peakBalance,
                        runningBalance
                );
            }

            MedicineInventoryDailyHistory history =
                    new MedicineInventoryDailyHistory();

            history.setInventoryId(inventory.getInventoryId());
            history.setHistoryDate(date);

            history.setInventoryClassification(
                    inventory.getInventoryClassification()
            );

            history.setExpiryDate(inventory.getExpiryDate());

            history.setOpeningQuantity(openingBalance);

            history.setReceiptInQuantity(movement.receiptIn);
            history.setTransferInQuantity(movement.transferIn);
            history.setAdjustmentInQuantity(movement.adjustmentIn);

            history.setConsumptionOutQuantity(
                    movement.consumptionOut
            );

            history.setConsumptionReversalQuantity(
                    movement.consumptionReversal
            );

            history.setTransferOutQuantity(movement.transferOut);
            history.setAdjustmentOutQuantity(movement.adjustmentOut);

            history.setExpiredWriteOffQuantity(
                    movement.expiredWriteOff
            );

            history.setReversalInQuantity(movement.reversalIn);
            history.setReversalOutQuantity(movement.reversalOut);

            history.setTestInQuantity(movement.testIn);
            history.setTestOutQuantity(movement.testOut);

            history.setClosingQuantity(runningBalance);
            history.setPeakQuantity(peakBalance);

            records.add(history);
        }

        if (runningBalance != inventory.getAvailableQuantity()) {
            throw new IllegalStateException(
                    "Chronological reconstruction does not match "
                            + "the current inventory quantity"
            );
        }

        return records;
    }

    // =========================================================
    // APPLY INDIVIDUAL STOCK MOVEMENT
    // =========================================================

    private long applyMovement(
            long currentBalance,
            MedicineStockTransaction transaction) {

        long quantity = transaction.getQuantity();

        return switch (transaction.getTransactionType()) {

            case "STOCK_IN", "ADJUSTMENT_IN" ->
                    Math.addExact(currentBalance, quantity);

            case "STOCK_OUT", "ADJUSTMENT_OUT",
                 "EXPIRED_WRITE_OFF" -> {

                if (quantity > currentBalance) {
                    throw new IllegalStateException(
                            "Historical stock becomes negative on "
                                    + transaction.getTransactionDate()
                                    + ". Transaction ID: "
                                    + transaction.getTransactionId()
                    );
                }

                yield currentBalance - quantity;
            }

            default -> throw new IllegalStateException(
                    "Unsupported transaction type during replay"
            );
        };
    }

    // =========================================================
    // RECORD DAILY MOVEMENT CATEGORIES
    // =========================================================

    private void recordMovement(
            MedicineInventory inventory,
            DailyMovement movement,
            MedicineStockTransaction transaction) {

        String classification =
                inventory.getInventoryClassification();

        String origin = transaction.getMovementOrigin();
        String type = transaction.getTransactionType();
        String purpose = transaction.getTransactionPurpose();

        long quantity = transaction.getQuantity();

        boolean testInventory =
                MedicineInventory.CLASSIFICATION_TEST.equals(
                        classification
                );

        // TEST inventory movements are recorded exclusively in
        // test_in_quantity and test_out_quantity. This includes
        // TEST reversals and TEST expired write-offs.
        if (testInventory) {

            if (isStockIncrease(type)) {
                movement.testIn = add(
                        movement.testIn,
                        quantity
                );

            } else {
                movement.testOut = add(
                        movement.testOut,
                        quantity
                );
            }

            return;
        }

        // OPERATIONAL reversal quantities are informational
        // subsets of the actual stock movements.
        if (MedicineStockTransaction.ORIGIN_REVERSAL.equals(origin)) {

            if (isStockIncrease(type)) {

                movement.reversalIn = add(
                        movement.reversalIn,
                        quantity
                );

                if (MedicineStockTransaction.PURPOSE_CONSUMPTION
                        .equals(purpose)) {

                    movement.consumptionReversal = add(
                            movement.consumptionReversal,
                            quantity
                    );
                }

            } else {

                movement.reversalOut = add(
                        movement.reversalOut,
                        quantity
                );
            }

            return;
        }

        switch (origin) {

            case MedicineStockTransaction.ORIGIN_RECEIPT -> {
                movement.receiptIn = add(
                        movement.receiptIn,
                        quantity
                );
            }

            case MedicineStockTransaction.ORIGIN_CONSUMPTION -> {
                movement.consumptionOut = add(
                        movement.consumptionOut,
                        quantity
                );
            }

            case MedicineStockTransaction.ORIGIN_TRANSFER -> {

                if ("STOCK_IN".equals(type)) {
                    movement.transferIn = add(
                            movement.transferIn,
                            quantity
                    );

                } else {
                    movement.transferOut = add(
                            movement.transferOut,
                            quantity
                    );
                }
            }

            case MedicineStockTransaction.ORIGIN_ADJUSTMENT -> {

                if ("ADJUSTMENT_IN".equals(type)) {
                    movement.adjustmentIn = add(
                            movement.adjustmentIn,
                            quantity
                    );

                } else {
                    movement.adjustmentOut = add(
                            movement.adjustmentOut,
                            quantity
                    );
                }
            }

            case MedicineStockTransaction.ORIGIN_EXPIRED_WRITE_OFF -> {
                movement.expiredWriteOff = add(
                        movement.expiredWriteOff,
                        quantity
                );
            }

            default -> throw new IllegalStateException(
                    "Unsupported operational movement origin"
            );
        }
    }

    private boolean isStockIncrease(String type) {

        return "STOCK_IN".equals(type)
                || "ADJUSTMENT_IN".equals(type);
    }

    private long add(long current, long quantity) {
        return Math.addExact(current, quantity);
    }

    // =========================================================
    // DAILY MOVEMENT TOTALS
    // =========================================================

    private static class DailyMovement {

        private long receiptIn;
        private long transferIn;
        private long adjustmentIn;

        private long consumptionOut;
        private long consumptionReversal;

        private long transferOut;
        private long adjustmentOut;
        private long expiredWriteOff;

        private long reversalIn;
        private long reversalOut;

        private long testIn;
        private long testOut;
    }
}
