
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.StockTransferReceiptRequest;
import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineStockTransfer;
import com.orchestriq.backend.entity.MedicineStockTransferBatch;
import com.orchestriq.backend.entity.MedicineStockTransferItem;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineStockTransactionRepository;
import com.orchestriq.backend.repository.MedicineStockTransferBatchRepository;
import com.orchestriq.backend.repository.MedicineStockTransferItemRepository;
import com.orchestriq.backend.repository.MedicineStockTransferRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:orchestriq_receipt_rollback_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1vcmNoZXN0cmlxLWFwcC10ZXN0LTEyMzQ1Njc4OTA=",
        "app.jwt.expiration-ms=900000"
})
class MedicineStockTransferReceiptRollbackIntegrationTests {

    private static final UUID HOSPITAL_STAFF_ROLE_ID =
            UUID.fromString("224e0eda-ad7b-474d-9251-f6d91b73dc92");

    private static final UUID PHARMACIST_DESIGNATION_ID =
            UUID.fromString("ee64b755-5c26-4354-b6ec-0e348b626107");

    @Autowired
    private MedicineStockTransferReceiptService receiptService;

    @Autowired
    private MedicineStockTransferRepository transferRepository;

    @Autowired
    private MedicineStockTransferItemRepository itemRepository;

    @Autowired
    private MedicineStockTransferBatchRepository batchRepository;

    @Autowired
    private MedicineInventoryRepository inventoryRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private MedicineStockTransactionRepository transactionRepository;

    @Test
    void receiptMustRollbackDestinationInventoryAndBatchUpdatesWhenTransactionPersistenceFails() {

        // Arrange: create independent test identifiers.
        UUID userId = UUID.randomUUID();
        UUID donorFacilityId = UUID.randomUUID();
        UUID recipientFacilityId = UUID.randomUUID();
        UUID medicineId = UUID.randomUUID();

        // Arrange: create a dispatched transfer.
        MedicineStockTransfer transfer = MedicineStockTransfer.create(
                "TRF-RB-" + UUID.randomUUID(),
                donorFacilityId,
                recipientFacilityId,
                "Receipt rollback integration test",
                userId
        );

        transfer.setStatus("DISPATCHED");
        transfer = transferRepository.saveAndFlush(transfer);

        UUID transferId = transfer.getTransferId();

        // Arrange: create the transfer item.
        MedicineStockTransferItem transferItem =
                MedicineStockTransferItem.create(
                        transferId,
                        medicineId,
                        10
                );

        transferItem.approveQuantity(10);
        transferItem = itemRepository.saveAndFlush(transferItem);

        UUID transferItemId = transferItem.getTransferItemId();

        // Arrange: create the original donor inventory batch.
        MedicineInventory sourceInventory = MedicineInventory.create(
                donorFacilityId,
                medicineId,
                "BATCH-RECEIPT-ROLLBACK",
                LocalDate.now().minusMonths(2),
                LocalDate.now().plusMonths(10),
                20,
                MedicineInventory.CLASSIFICATION_OPERATIONAL,
                userId
        );

        sourceInventory = inventoryRepository.saveAndFlush(sourceInventory);

        UUID sourceInventoryId = sourceInventory.getInventoryId();

        // Arrange: create a dispatched transfer batch.
        MedicineStockTransferBatch transferBatch =
                MedicineStockTransferBatch.create(
                        transferItemId,
                        sourceInventoryId,
                        10
                );

        transferBatch = batchRepository.saveAndFlush(transferBatch);

        UUID transferBatchId = transferBatch.getTransferBatchId();

        // Arrange: authenticate an active recipient-facility pharmacist.
        User pharmacist = mock(User.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        when(pharmacist.getStatus()).thenReturn("ACTIVE");
        when(pharmacist.getRoleId()).thenReturn(HOSPITAL_STAFF_ROLE_ID);
        when(pharmacist.getDesignationId()).thenReturn(PHARMACIST_DESIGNATION_ID);
        when(pharmacist.getFacilityId()).thenReturn(recipientFacilityId);

        // Arrange: deliberately fail stock transaction persistence.
        doThrow(new RuntimeException("Simulated stock transaction persistence failure"))
                .when(transactionRepository)
                .saveAllAndFlush(anyList());

        // Arrange: prepare the receipt request.
        StockTransferReceiptRequest request =
                new StockTransferReceiptRequest();

        StockTransferReceiptRequest.ReceivedBatchItem receivedBatch =
                new StockTransferReceiptRequest.ReceivedBatchItem();

        receivedBatch.setTransferBatchId(transferBatchId);
        receivedBatch.setReceivedQuantity(10);

        request.setBatches(List.of(receivedBatch));
        request.setRemarks("Testing receipt transactional rollback");

        // Act + Assert: receipt must fail at transaction persistence.
        assertThrows(
                RuntimeException.class,
                () -> receiptService.receiveTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        // Assert: transaction persistence was attempted.
        verify(transactionRepository, times(1))
                .saveAllAndFlush(anyList());

        assertFalse(
                inventoryRepository.findAll()
                        .stream()
                        .anyMatch(inventory ->
                                recipientFacilityId.equals(inventory.getFacilityId())
                                        && medicineId.equals(inventory.getMedicineId())
                                        && "BATCH-RECEIPT-ROLLBACK".equals(
                                        inventory.getBatchNumber()
                                )
                        ),
                "Destination inventory must not exist after transaction rollback"
        );

        // Assert: transfer batch receipt details must be rolled back.
        MedicineStockTransferBatch reloadedBatch =
                batchRepository.findById(transferBatchId).orElseThrow();

        assertEquals(0, reloadedBatch.getReceivedQuantity());
        assertNull(reloadedBatch.getDestinationInventoryId());

        // Assert: transfer must remain DISPATCHED.
        MedicineStockTransfer reloadedTransfer =
                transferRepository.findById(transferId).orElseThrow();

        assertEquals("DISPATCHED", reloadedTransfer.getStatus());
    }
}
