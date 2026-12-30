
package com.orchestriq.backend.entity;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MedicineStockTransactionTests {

    @Test
    void shouldAcceptAllSixValidMovementOrigins() {

        MedicineStockTransaction transaction =
                new MedicineStockTransaction();

        String[] validOrigins = {
                MedicineStockTransaction.ORIGIN_RECEIPT,
                MedicineStockTransaction.ORIGIN_CONSUMPTION,
                MedicineStockTransaction.ORIGIN_TRANSFER,
                MedicineStockTransaction.ORIGIN_ADJUSTMENT,
                MedicineStockTransaction.ORIGIN_EXPIRED_WRITE_OFF,
                MedicineStockTransaction.ORIGIN_REVERSAL
        };

        for (String origin : validOrigins) {
            assertDoesNotThrow(
                    () -> transaction.setMovementOrigin(origin)
            );

            assertEquals(origin, transaction.getMovementOrigin());
        }
    }

    @Test
    void shouldRejectNullMovementOrigin() {

        MedicineStockTransaction transaction =
                new MedicineStockTransaction();

        assertThrows(
                IllegalArgumentException.class,
                () -> transaction.setMovementOrigin(null)
        );
    }

    @Test
    void shouldRejectBlankMovementOrigin() {

        MedicineStockTransaction transaction =
                new MedicineStockTransaction();

        assertThrows(
                IllegalArgumentException.class,
                () -> transaction.setMovementOrigin(" ")
        );
    }

    @Test
    void shouldRejectUnknownMovementOrigin() {

        MedicineStockTransaction transaction =
                new MedicineStockTransaction();

        assertThrows(
                IllegalArgumentException.class,
                () -> transaction.setMovementOrigin("UNKNOWN")
        );
    }

    @Test
    void shouldRejectMovementOriginLongerThanThirtyCharacters() {

        MedicineStockTransaction transaction =
                new MedicineStockTransaction();

        String invalidOrigin = "A".repeat(31);

        assertThrows(
                IllegalArgumentException.class,
                () -> transaction.setMovementOrigin(invalidOrigin)
        );
    }

    @Test
    void shouldRejectMissingOriginBeforePersistence() {

        MedicineStockTransaction transaction =
                new MedicineStockTransaction();

        assertThrows(
                IllegalArgumentException.class,
                transaction::onCreate
        );
    }

    @Test
    void shouldAllowPersistenceWithValidOrigin() {

        MedicineStockTransaction transaction =
                MedicineStockTransaction.create(
                        UUID.randomUUID(),
                        "STOCK_IN",
                        100,
                        0,
                        100,
                        "DISTRICT_ALLOCATION",
                        "TEST-RECEIPT-001",
                        "Valid receipt test",
                        UUID.randomUUID(),
                        MedicineStockTransaction.PURPOSE_RECEIPT,
                        null,
                        null
                );

        transaction.setMovementOrigin(
                MedicineStockTransaction.ORIGIN_RECEIPT
        );

        assertDoesNotThrow(transaction::onCreate);
        assertNotNull(transaction.getTransactionDate());
    }
}
