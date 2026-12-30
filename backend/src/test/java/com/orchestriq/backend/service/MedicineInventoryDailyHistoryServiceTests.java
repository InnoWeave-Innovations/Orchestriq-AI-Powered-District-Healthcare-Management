
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineInventoryDailyHistory;
import com.orchestriq.backend.entity.MedicineStockTransaction;

import com.orchestriq.backend.repository.MedicineInventoryDailyHistoryRepository;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineStockTransactionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineInventoryDailyHistoryServiceTests {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    @Mock
    private MedicineInventoryRepository inventoryRepository;

    @Mock
    private MedicineStockTransactionRepository transactionRepository;

    @Mock
    private MedicineInventoryDailyHistoryRepository historyRepository;

    private MedicineInventoryDailyHistoryService historyService;

    private UUID inventoryId;

    private LocalDate today;

    private OffsetDateTime dayStart;

    private OffsetDateTime now;

    @BeforeEach
    void setUp() {

        historyService = new MedicineInventoryDailyHistoryService(
                inventoryRepository,
                transactionRepository,
                historyRepository
        );

        inventoryId = UUID.randomUUID();

        // Use yesterday so test transactions are always in the past.
        today = LocalDate.now(BUSINESS_ZONE).minusDays(1);

        dayStart = today.atStartOfDay(BUSINESS_ZONE)
                .toOffsetDateTime();

        // Keep all test transactions on the same calendar day.
        now = today.atTime(12, 0)
                .atZone(BUSINESS_ZONE)
                .toOffsetDateTime();
    }

    // =========================================================
    // TEST 1: SAME-DAY RECEIPT AND COMPLETE CONSUMPTION
    // =========================================================

    @Test
    void shouldCalculatePeakQuantityWhenStockIsReceivedAndConsumedSameDay() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        0
                );

        MedicineStockTransaction receipt =
                createTransaction(
                        1L,
                        10,
                        0,
                        10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(2),
                        null
                );

        MedicineStockTransaction consumption =
                createTransaction(
                        2L,
                        10,
                        10,
                        0,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_CONSUMPTION,
                        now.minusMinutes(1),
                        null
                );

        prepareMocks(
                inventory,
                List.of(receipt, consumption)
        );

        int generatedRecords =
                historyService.rebuildInventoryHistory(inventoryId);

        assertEquals(2, generatedRecords);

        MedicineInventoryDailyHistory history =
                captureSavedHistory().get(0);

        assertEquals(0L, history.getOpeningQuantity());
        assertEquals(10L, history.getReceiptInQuantity());
        assertEquals(10L, history.getConsumptionOutQuantity());
        assertEquals(0L, history.getClosingQuantity());

        // The batch was available during the day.
        assertEquals(10L, history.getPeakQuantity());
    }

    // =========================================================
    // TEST 2: BACKDATED TRANSACTION
    // =========================================================

    @Test
    void shouldReplayBackdatedTransactionsChronologically() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        11
                );

        OffsetDateTime earlierReceiptDate =
                now.minusMinutes(3);

        OffsetDateTime firstReceiptDate =
                now.minusMinutes(2);

        OffsetDateTime consumptionDate =
                now.minusMinutes(1);

        // Posting sequence 1: first receipt.
        MedicineStockTransaction firstReceipt =
                createTransaction(
                        1L,
                        10,
                        0,
                        10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        firstReceiptDate,
                        null
                );

        // Posting sequence 2: consumption.
        MedicineStockTransaction consumption =
                createTransaction(
                        2L,
                        4,
                        10,
                        6,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_CONSUMPTION,
                        consumptionDate,
                        null
                );

        // Posting sequence 3: a transaction entered later,
        // but effective earlier than the first two transactions.
        MedicineStockTransaction backdatedReceipt =
                createTransaction(
                        3L,
                        5,
                        6,
                        11,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        earlierReceiptDate,
                        null
                );

        prepareMocks(
                inventory,
                List.of(
                        firstReceipt,
                        consumption,
                        backdatedReceipt
                )
        );

        historyService.rebuildInventoryHistory(inventoryId);

        MedicineInventoryDailyHistory history =
                captureSavedHistory().get(0);

        // Effective chronological order:
        // +5, +10, -4 = 11.
        assertEquals(15L, history.getReceiptInQuantity());
        assertEquals(4L, history.getConsumptionOutQuantity());
        assertEquals(11L, history.getClosingQuantity());
        assertEquals(15L, history.getPeakQuantity());
    }

    // =========================================================
    // TEST 3: TEST INVENTORY SEPARATION
    // =========================================================

    @Test
    void shouldRecordTestInventoryMovementsSeparately() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_TEST,
                        7
                );

        MedicineStockTransaction receipt =
                createTransaction(
                        1L,
                        10,
                        0,
                        10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_TEST,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(2),
                        null
                );

        MedicineStockTransaction issue =
                createTransaction(
                        2L,
                        3,
                        10,
                        7,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_TEST,
                        MedicineStockTransaction.ORIGIN_CONSUMPTION,
                        now.minusMinutes(1),
                        null
                );

        prepareMocks(
                inventory,
                List.of(receipt, issue)
        );

        historyService.rebuildInventoryHistory(inventoryId);

        MedicineInventoryDailyHistory history =
                captureSavedHistory().get(0);

        assertEquals(
                MedicineInventory.CLASSIFICATION_TEST,
                history.getInventoryClassification()
        );

        assertEquals(10L, history.getTestInQuantity());
        assertEquals(3L, history.getTestOutQuantity());

        // TEST movements must not populate operational columns.
        assertEquals(0L, history.getReceiptInQuantity());
        assertEquals(0L, history.getConsumptionOutQuantity());
        assertEquals(0L, history.getTransferInQuantity());
        assertEquals(0L, history.getTransferOutQuantity());
        assertEquals(0L, history.getAdjustmentInQuantity());
        assertEquals(0L, history.getAdjustmentOutQuantity());

        assertEquals(7L, history.getClosingQuantity());
        assertEquals(10L, history.getPeakQuantity());
    }

    // =========================================================
    // TEST 4: CONSUMPTION REVERSAL
    // =========================================================

    @Test
    void shouldRecordConsumptionReversalWithoutDoubleCounting() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        10
                );

        MedicineStockTransaction receipt =
                createTransaction(
                        1L,
                        10,
                        0,
                        10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(3),
                        null
                );

        MedicineStockTransaction consumption =
                createTransaction(
                        2L,
                        4,
                        10,
                        6,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_CONSUMPTION,
                        now.minusMinutes(2),
                        null
                );

        MedicineStockTransaction reversal =
                createTransaction(
                        3L,
                        4,
                        6,
                        10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_REVERSAL,
                        now.minusMinutes(1),
                        consumption.getTransactionId()
                );

        prepareMocks(
                inventory,
                List.of(receipt, consumption, reversal)
        );

        historyService.rebuildInventoryHistory(inventoryId);

        MedicineInventoryDailyHistory history =
                captureSavedHistory().get(0);

        assertEquals(4L, history.getConsumptionOutQuantity());
        assertEquals(4L, history.getConsumptionReversalQuantity());
        assertEquals(4L, history.getReversalInQuantity());

        // Reversal is an informational subset of stock movement.
        // It must not be added a second time to closing quantity.
        assertEquals(10L, history.getClosingQuantity());

        assertEquals(10L, history.getPeakQuantity());
    }

    // =========================================================
    // TEST 5: REJECT IMPOSSIBLE CHRONOLOGICAL STOCK
    // =========================================================

    @Test
    void shouldRejectBackdatedMovementThatCreatesNegativeHistoricalStock() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        0
                );

        // Posting sequence is valid:
        // +5 followed by -5.
        //
        // Effective chronology is invalid:
        // -5 happens before +5.

        MedicineStockTransaction receipt =
                createTransaction(
                        1L,
                        5,
                        0,
                        5,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(1),
                        null
                );

        MedicineStockTransaction backdatedConsumption =
                createTransaction(
                        2L,
                        5,
                        5,
                        0,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_CONSUMPTION,
                        now.minusMinutes(2),
                        null
                );

        prepareMocks(
                inventory,
                List.of(receipt, backdatedConsumption)
        );

        assertThrows(
                IllegalStateException.class,
                () -> historyService.rebuildInventoryHistory(inventoryId)
        );

        // Failed reconstruction must not replace existing history.
        verify(historyRepository, never())
                .deleteByInventoryIdAndHistoryDateGreaterThanEqual(
                        any(UUID.class),
                        any(LocalDate.class)
                );

        verify(historyRepository, never())
                .saveAllAndFlush(anyList());
    }


    // =========================================================
    // TEST 6: REJECT REVERSAL WITH UNKNOWN ORIGINAL
    // =========================================================

    @Test
    void shouldRejectReversalReferencingUnknownTransaction() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        14
                );

        MedicineStockTransaction receipt =
                createTransaction(
                        1L, 10, 0, 10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(3),
                        null
                );

        MedicineStockTransaction reversal =
                createTransaction(
                        2L, 4, 10, 14,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_REVERSAL,
                        now.minusMinutes(1),
                        UUID.randomUUID()
                );

        prepareMocks(inventory, List.of(receipt, reversal));

        assertThrows(
                IllegalStateException.class,
                () -> historyService.rebuildInventoryHistory(inventoryId)
        );

        verify(historyRepository, never()).saveAllAndFlush(anyList());
    }

    // =========================================================
    // TEST 7: REJECT REVERSAL WITH WRONG MOVEMENT TYPE
    // =========================================================

    @Test
    void shouldRejectReversalWithIncorrectTransactionType() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        2
                );

        MedicineStockTransaction receipt =
                createTransaction(
                        1L, 10, 0, 10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(3),
                        null
                );

        MedicineStockTransaction consumption =
                createTransaction(
                        2L, 4, 10, 6,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_CONSUMPTION,
                        now.minusMinutes(2),
                        null
                );

        // A consumption reversal must be STOCK_IN, not STOCK_OUT.
        MedicineStockTransaction reversal =
                createTransaction(
                        3L, 4, 6, 2,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_REVERSAL,
                        now.minusMinutes(1),
                        consumption.getTransactionId()
                );

        prepareMocks(
                inventory,
                List.of(receipt, consumption, reversal)
        );

        assertThrows(
                IllegalStateException.class,
                () -> historyService.rebuildInventoryHistory(inventoryId)
        );

        verify(historyRepository, never()).saveAllAndFlush(anyList());
    }

    // =========================================================
    // TEST 8: REJECT REVERSAL WITH MISMATCHED QUANTITY
    // =========================================================

    @Test
    void shouldRejectReversalWithMismatchedQuantity() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        9
                );

        MedicineStockTransaction receipt =
                createTransaction(
                        1L, 10, 0, 10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(3),
                        null
                );

        MedicineStockTransaction consumption =
                createTransaction(
                        2L, 4, 10, 6,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_CONSUMPTION,
                        now.minusMinutes(2),
                        null
                );

        // Original quantity is 4, but reversal quantity is 3.
        MedicineStockTransaction reversal =
                createTransaction(
                        3L, 3, 6, 9,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_REVERSAL,
                        now.minusMinutes(1),
                        consumption.getTransactionId()
                );

        prepareMocks(
                inventory,
                List.of(receipt, consumption, reversal)
        );

        assertThrows(
                IllegalStateException.class,
                () -> historyService.rebuildInventoryHistory(inventoryId)
        );

        verify(historyRepository, never()).saveAllAndFlush(anyList());
    }

    // =========================================================
    // TEST 9: REJECT MULTIPLE REVERSALS OF SAME ORIGINAL
    // =========================================================

    @Test
    void shouldRejectMultipleReversalsOfSameOriginalTransaction() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        14
                );

        MedicineStockTransaction receipt =
                createTransaction(
                        1L, 10, 0, 10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(5),
                        null
                );

        MedicineStockTransaction consumption =
                createTransaction(
                        2L, 4, 10, 6,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_CONSUMPTION,
                        now.minusMinutes(4),
                        null
                );

        MedicineStockTransaction firstReversal =
                createTransaction(
                        3L, 4, 6, 10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_REVERSAL,
                        now.minusMinutes(3),
                        consumption.getTransactionId()
                );

        MedicineStockTransaction secondReversal =
                createTransaction(
                        4L, 4, 10, 14,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_CONSUMPTION,
                        MedicineStockTransaction.ORIGIN_REVERSAL,
                        now.minusMinutes(2),
                        consumption.getTransactionId()
                );

        prepareMocks(
                inventory,
                List.of(
                        receipt,
                        consumption,
                        firstReversal,
                        secondReversal
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> historyService.rebuildInventoryHistory(inventoryId)
        );

        verify(historyRepository, never()).saveAllAndFlush(anyList());
    }

    // =========================================================
    // TEST 10: REJECT REVERSAL OF ANOTHER REVERSAL
    // =========================================================

    @Test
    void shouldRejectReversalOfAnotherReversal() {

        MedicineInventory inventory =
                createInventory(
                        MedicineInventory.CLASSIFICATION_OPERATIONAL,
                        10
                );

        MedicineStockTransaction receipt =
                createTransaction(
                        1L, 10, 0, 10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_RECEIPT,
                        now.minusMinutes(4),
                        null
                );

        MedicineStockTransaction firstReversal =
                createTransaction(
                        2L, 10, 10, 0,
                        "STOCK_OUT",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_REVERSAL,
                        now.minusMinutes(3),
                        receipt.getTransactionId()
                );

        MedicineStockTransaction secondReversal =
                createTransaction(
                        3L, 10, 0, 10,
                        "STOCK_IN",
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        MedicineStockTransaction.ORIGIN_REVERSAL,
                        now.minusMinutes(2),
                        firstReversal.getTransactionId()
                );

        prepareMocks(
                inventory,
                List.of(receipt, firstReversal, secondReversal)
        );

        assertThrows(
                IllegalStateException.class,
                () -> historyService.rebuildInventoryHistory(inventoryId)
        );

        verify(historyRepository, never()).saveAllAndFlush(anyList());
    }

    // =========================================================
    // COMMON TEST HELPERS
    // =========================================================

    private MedicineInventory createInventory(
            String classification,
            int availableQuantity) {

        MedicineInventory inventory =
                mock(MedicineInventory.class);

        when(inventory.getInventoryId())
                .thenReturn(inventoryId);

        when(inventory.getCreatedAt())
                .thenReturn(dayStart);

        when(inventory.getExpiryDate())
                .thenReturn(today.plusYears(1));

        when(inventory.getAvailableQuantity())
                .thenReturn(availableQuantity);

        when(inventory.getInventoryClassification())
                .thenReturn(classification);

        return inventory;
    }

    private MedicineStockTransaction createTransaction(
            long sequence,
            int quantity,
            int previousQuantity,
            int newQuantity,
            String transactionType,
            String purpose,
            String origin,
            OffsetDateTime transactionDate,
            UUID reversesTransactionId) {

        MedicineStockTransaction transaction =
                mock(MedicineStockTransaction.class);

        lenient().when(transaction.getTransactionId())
                .thenReturn(UUID.randomUUID());

        when(transaction.getLedgerSequence())
                .thenReturn(sequence);

        when(transaction.getQuantity())
                .thenReturn(quantity);

        when(transaction.getPreviousQuantity())
                .thenReturn(previousQuantity);

        when(transaction.getNewQuantity())
                .thenReturn(newQuantity);

        when(transaction.getTransactionType())
                .thenReturn(transactionType);

        when(transaction.getTransactionPurpose())
                .thenReturn(purpose);

        when(transaction.getMovementOrigin())
                .thenReturn(origin);

        when(transaction.getTransactionDate())
                .thenReturn(transactionDate);

        lenient().when(transaction.getReversesTransactionId())
                .thenReturn(reversesTransactionId);

        return transaction;
    }

    private void prepareMocks(
            MedicineInventory inventory,
            List<MedicineStockTransaction> transactions) {

        when(inventoryRepository.findByIdForUpdate(inventoryId))
                .thenReturn(Optional.of(inventory));

        when(transactionRepository
                .findByInventoryIdOrderByLedgerSequenceAsc(inventoryId))
                .thenReturn(transactions);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<MedicineInventoryDailyHistory> captureSavedHistory() {

        ArgumentCaptor<List<MedicineInventoryDailyHistory>> captor =
                (ArgumentCaptor) ArgumentCaptor.forClass(List.class);

        verify(historyRepository)
                .saveAllAndFlush(captor.capture());

        return captor.getValue();
    }
}
