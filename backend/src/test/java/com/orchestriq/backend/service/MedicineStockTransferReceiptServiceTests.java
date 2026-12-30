
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.StockTransferReceiptRequest;
import com.orchestriq.backend.entity.*;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineStockTransactionRepository;
import com.orchestriq.backend.repository.MedicineStockTransferBatchRepository;
import com.orchestriq.backend.repository.MedicineStockTransferItemRepository;
import com.orchestriq.backend.repository.MedicineStockTransferRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineStockTransferReceiptServiceTests {

    private static final UUID HOSPITAL_STAFF_ROLE_ID =
            UUID.fromString("224e0eda-ad7b-474d-9251-f6d91b73dc92");

    private static final UUID PHARMACIST_DESIGNATION_ID =
            UUID.fromString("ee64b755-5c26-4354-b6ec-0e348b626107");

    @Mock
    private MedicineStockTransferRepository transferRepository;

    @Mock
    private MedicineStockTransferItemRepository itemRepository;

    @Mock
    private MedicineStockTransferBatchRepository batchRepository;

    @Mock
    private MedicineInventoryRepository inventoryRepository;

    @Mock
    private MedicineStockTransactionRepository transactionRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private MedicineStockTransferReceiptService service;

    private UUID userId;
    private UUID transferId;
    private UUID donorFacilityId;
    private UUID recipientFacilityId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        transferId = UUID.randomUUID();
        donorFacilityId = UUID.randomUUID();
        recipientFacilityId = UUID.randomUUID();
    }

    private User activePharmacist(UUID facilityId) {

        User pharmacist = mock(User.class);

        lenient().when(pharmacist.getStatus()).thenReturn("ACTIVE");
        lenient().when(pharmacist.getRoleId())
                .thenReturn(HOSPITAL_STAFF_ROLE_ID);
        lenient().when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);
        lenient().when(pharmacist.getFacilityId())
                .thenReturn(facilityId);

        return pharmacist;
    }

    private MedicineStockTransfer dispatchedTransfer() {

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        lenient().when(transfer.getStatus())
                .thenReturn("DISPATCHED");

        lenient().when(transfer.getSourceFacilityId())
                .thenReturn(donorFacilityId);

        lenient().when(transfer.getDestinationFacilityId())
                .thenReturn(recipientFacilityId);

        return transfer;
    }

    @Test
    void nonPharmacistCannotReceiveTransfer() {

        User user = mock(User.class);

        when(user.getStatus()).thenReturn("ACTIVE");
        when(user.getRoleId()).thenReturn(UUID.randomUUID());

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.receiveTransfer(
                        transferId,
                        new StockTransferReceiptRequest(),
                        userId
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                transferRepository,
                itemRepository,
                batchRepository,
                inventoryRepository,
                transactionRepository
        );
    }

    @Test
    void pharmacistFromAnotherFacilityCannotReceiveTransfer() {

        User pharmacist = activePharmacist(donorFacilityId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer = dispatchedTransfer();

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.receiveTransfer(
                        transferId,
                        new StockTransferReceiptRequest(),
                        userId
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                itemRepository,
                batchRepository,
                inventoryRepository,
                transactionRepository
        );
    }

    @Test
    void pharmacistCannotReceiveTransferThatIsNotDispatched() {

        User pharmacist = activePharmacist(recipientFacilityId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.receiveTransfer(
                        transferId,
                        new StockTransferReceiptRequest(),
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                itemRepository,
                batchRepository,
                inventoryRepository,
                transactionRepository
        );
    }



    @Test
    void receivedQuantityCannotExceedDispatchedQuantity() {

        User pharmacist = activePharmacist(recipientFacilityId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer = dispatchedTransfer();

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        UUID transferItemId = UUID.randomUUID();
        UUID transferBatchId = UUID.randomUUID();

        MedicineStockTransferItem transferItem =
                mock(MedicineStockTransferItem.class);

        when(transferItem.getTransferItemId())
                .thenReturn(transferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(transferItem));

        MedicineStockTransferBatch transferBatch =
                mock(MedicineStockTransferBatch.class);

        when(transferBatch.getTransferBatchId())
                .thenReturn(transferBatchId);

        lenient().when(transferBatch.getTransferItemId())
                .thenReturn(transferItemId);

        when(transferBatch.getDestinationInventoryId())
                .thenReturn(null);

        lenient().when(transferBatch.getReceivedQuantity())
                .thenReturn(0);

        when(transferBatch.getDispatchedQuantity())
                .thenReturn(10);

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of(transferBatch));

        StockTransferReceiptRequest request =
                new StockTransferReceiptRequest();

        StockTransferReceiptRequest.ReceivedBatchItem receivedBatch =
                new StockTransferReceiptRequest.ReceivedBatchItem();

        receivedBatch.setTransferBatchId(transferBatchId);
        receivedBatch.setReceivedQuantity(11);

        request.setBatches(List.of(receivedBatch));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.receiveTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(transferBatch).getDispatchedQuantity();

        verifyNoInteractions(
                inventoryRepository,
                transactionRepository
        );

        verify(transferBatch, never())
                .confirmReceipt(any(), any());

        verify(transferRepository, never())
                .saveAndFlush(any());
    }

    @Test
    void duplicateBatchIdsInReceiptRequestMustBeRejected() {

        User pharmacist = activePharmacist(recipientFacilityId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer = dispatchedTransfer();

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        UUID transferItemId = UUID.randomUUID();

        MedicineStockTransferItem transferItem =
                mock(MedicineStockTransferItem.class);

        when(transferItem.getTransferItemId())
                .thenReturn(transferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(transferItem));

        UUID firstBatchId = UUID.randomUUID();
        UUID secondBatchId = UUID.randomUUID();

        MedicineStockTransferBatch firstBatch =
                mock(MedicineStockTransferBatch.class);

        MedicineStockTransferBatch secondBatch =
                mock(MedicineStockTransferBatch.class);

        when(firstBatch.getTransferBatchId())
                .thenReturn(firstBatchId);

        when(secondBatch.getTransferBatchId())
                .thenReturn(secondBatchId);

        when(firstBatch.getDestinationInventoryId()).thenReturn(null);
        when(secondBatch.getDestinationInventoryId()).thenReturn(null);

        when(firstBatch.getReceivedQuantity()).thenReturn(0);
        when(secondBatch.getReceivedQuantity()).thenReturn(0);

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of(firstBatch, secondBatch));

        StockTransferReceiptRequest request =
                new StockTransferReceiptRequest();

        StockTransferReceiptRequest.ReceivedBatchItem firstReceipt =
                new StockTransferReceiptRequest.ReceivedBatchItem();

        firstReceipt.setTransferBatchId(firstBatchId);
        firstReceipt.setReceivedQuantity(5);

        StockTransferReceiptRequest.ReceivedBatchItem secondReceipt =
                new StockTransferReceiptRequest.ReceivedBatchItem();

        secondReceipt.setTransferBatchId(firstBatchId);
        secondReceipt.setReceivedQuantity(5);

        request.setBatches(List.of(firstReceipt, secondReceipt));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.receiveTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                inventoryRepository,
                transactionRepository
        );

        verify(firstBatch, never()).confirmReceipt(any(), any());
        verify(secondBatch, never()).confirmReceipt(any(), any());

        verify(transferRepository, never()).saveAndFlush(any());
    }

    @Test
    void batchFromAnotherTransferMustBeRejected() {

        User pharmacist = activePharmacist(recipientFacilityId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer = dispatchedTransfer();

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        UUID transferItemId = UUID.randomUUID();
        UUID actualBatchId = UUID.randomUUID();
        UUID foreignBatchId = UUID.randomUUID();

        MedicineStockTransferItem transferItem =
                mock(MedicineStockTransferItem.class);

        when(transferItem.getTransferItemId())
                .thenReturn(transferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(transferItem));

        MedicineStockTransferBatch actualBatch =
                mock(MedicineStockTransferBatch.class);

        when(actualBatch.getTransferBatchId())
                .thenReturn(actualBatchId);

        when(actualBatch.getDestinationInventoryId())
                .thenReturn(null);

        when(actualBatch.getReceivedQuantity())
                .thenReturn(0);

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of(actualBatch));

        StockTransferReceiptRequest request =
                new StockTransferReceiptRequest();

        StockTransferReceiptRequest.ReceivedBatchItem receivedBatch =
                new StockTransferReceiptRequest.ReceivedBatchItem();

        receivedBatch.setTransferBatchId(foreignBatchId);
        receivedBatch.setReceivedQuantity(5);

        request.setBatches(List.of(receivedBatch));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.receiveTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                inventoryRepository,
                transactionRepository
        );

        verify(actualBatch, never()).confirmReceipt(any(), any());

        verify(transferRepository, never()).saveAndFlush(any());
    }

    @Test
    void successfulFullReceiptMustCreateDestinationInventoryAndStockInTransaction() {

        User pharmacist = activePharmacist(recipientFacilityId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer = dispatchedTransfer();

        UUID medicineId = UUID.randomUUID();
        UUID transferItemId = UUID.randomUUID();
        UUID sourceInventoryId = UUID.randomUUID();
        UUID destinationInventoryId = UUID.randomUUID();
        UUID transferBatchId = UUID.randomUUID();

        when(transfer.getTransferId()).thenReturn(transferId);
        when(transfer.getTransferNumber()).thenReturn("TR-TEST-001");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem transferItem =
                mock(MedicineStockTransferItem.class);

        when(transferItem.getTransferItemId()).thenReturn(transferItemId);
        when(transferItem.getMedicineId()).thenReturn(medicineId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(transferItem));

        MedicineStockTransferBatch transferBatch =
                mock(MedicineStockTransferBatch.class);

        when(transferBatch.getTransferBatchId()).thenReturn(transferBatchId);
        when(transferBatch.getTransferItemId()).thenReturn(transferItemId);
        when(transferBatch.getSourceInventoryId()).thenReturn(sourceInventoryId);
        when(transferBatch.getDispatchedQuantity()).thenReturn(10);
        when(transferBatch.getDestinationInventoryId()).thenReturn(null);
        when(transferBatch.getReceivedQuantity()).thenReturn(0);

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of(transferBatch));

        MedicineInventory sourceInventory =
                mock(MedicineInventory.class);

        when(sourceInventory.getFacilityId()).thenReturn(donorFacilityId);
        when(sourceInventory.getMedicineId()).thenReturn(medicineId);
        when(sourceInventory.getBatchNumber()).thenReturn("BATCH-001");
        when(sourceInventory.getManufacturingDate())
                .thenReturn(java.time.LocalDate.now().minusMonths(2));
        when(sourceInventory.getExpiryDate())
                .thenReturn(java.time.LocalDate.now().plusMonths(10));
        when(sourceInventory.getInventoryClassification())
                .thenReturn(MedicineInventory.CLASSIFICATION_OPERATIONAL);

        when(inventoryRepository.findById(sourceInventoryId))
                .thenReturn(Optional.of(sourceInventory));

        MedicineInventory savedDestinationInventory =
                mock(MedicineInventory.class);

        when(savedDestinationInventory.getInventoryId())
                .thenReturn(destinationInventoryId);

        when(inventoryRepository.findBatchForUpdate(
                recipientFacilityId,
                medicineId,
                "BATCH-001"
        )).thenReturn(Optional.empty());

        when(inventoryRepository.saveAndFlush(any(MedicineInventory.class)))
                .thenReturn(savedDestinationInventory);

        StockTransferReceiptRequest request =
                new StockTransferReceiptRequest();

        StockTransferReceiptRequest.ReceivedBatchItem receivedBatch =
                new StockTransferReceiptRequest.ReceivedBatchItem();

        receivedBatch.setTransferBatchId(transferBatchId);
        receivedBatch.setReceivedQuantity(10);

        request.setBatches(List.of(receivedBatch));
        request.setRemarks("Full quantity received");

// Return the saved transfer instead of Mockito's default null.
        when(transferRepository.saveAndFlush(transfer))
                .thenReturn(transfer);

// Execute receipt processing.
        service.receiveTransfer(transferId, request, userId);

        verify(inventoryRepository).saveAndFlush(
                any(MedicineInventory.class)
        );

        verify(transferBatch).confirmReceipt(
                destinationInventoryId,
                10
        );

        org.mockito.ArgumentCaptor<List<MedicineStockTransaction>>
                transactionCaptor =
                org.mockito.ArgumentCaptor.forClass(List.class);

        verify(transactionRepository).saveAllAndFlush(
                transactionCaptor.capture()
        );

        List<MedicineStockTransaction> savedTransactions =
                transactionCaptor.getValue();

        assertEquals(1, savedTransactions.size());

        MedicineStockTransaction transaction =
                savedTransactions.get(0);

        assertEquals(destinationInventoryId, transaction.getInventoryId());
        assertEquals("STOCK_IN", transaction.getTransactionType());
        assertEquals(10, transaction.getQuantity());
        assertEquals(0, transaction.getPreviousQuantity());
        assertEquals(10, transaction.getNewQuantity());
        assertEquals(
                MedicineStockTransaction.ORIGIN_TRANSFER,
                transaction.getMovementOrigin()
        );
        assertEquals(
                MedicineStockTransaction.PURPOSE_TRANSFER,
                transaction.getTransactionPurpose()
        );

        verify(transfer).setStatus("RECEIVED");
        verify(transferRepository).saveAndFlush(transfer);
    }

    @Test
    void receiptMustIncludeEveryDispatchedBatch() {

        User pharmacist = activePharmacist(recipientFacilityId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer = dispatchedTransfer();

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        UUID transferItemId = UUID.randomUUID();

        MedicineStockTransferItem transferItem =
                mock(MedicineStockTransferItem.class);

        when(transferItem.getTransferItemId())
                .thenReturn(transferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(transferItem));

        // Two batches were dispatched for this transfer item.
        MedicineStockTransferBatch firstBatch =
                mock(MedicineStockTransferBatch.class);

        MedicineStockTransferBatch secondBatch =
                mock(MedicineStockTransferBatch.class);

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of(firstBatch, secondBatch));

        // The request accounts for only one of the two batches.
        StockTransferReceiptRequest request =
                new StockTransferReceiptRequest();

        StockTransferReceiptRequest.ReceivedBatchItem receivedBatch =
                new StockTransferReceiptRequest.ReceivedBatchItem();

        receivedBatch.setTransferBatchId(UUID.randomUUID());
        receivedBatch.setReceivedQuantity(5);

        request.setBatches(List.of(receivedBatch));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.receiveTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // Reject before inventory or transaction processing.
        verifyNoInteractions(
                inventoryRepository,
                transactionRepository
        );

        // No batch receipt should be confirmed.
        verify(firstBatch, never())
                .confirmReceipt(any(), any());

        verify(secondBatch, never())
                .confirmReceipt(any(), any());

        // Transfer must not be persisted.
        verify(transferRepository, never())
                .saveAndFlush(any());
    }

    @Test
    void successfulPartialReceiptMustSetPartiallyReceivedStatus() {

        User pharmacist = activePharmacist(recipientFacilityId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer = dispatchedTransfer();

        UUID medicineId = UUID.randomUUID();
        UUID transferItemId = UUID.randomUUID();
        UUID sourceInventoryId = UUID.randomUUID();
        UUID destinationInventoryId = UUID.randomUUID();
        UUID transferBatchId = UUID.randomUUID();

        when(transfer.getTransferId()).thenReturn(transferId);
        when(transfer.getTransferNumber()).thenReturn("TR-TEST-002");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem transferItem =
                mock(MedicineStockTransferItem.class);

        when(transferItem.getTransferItemId()).thenReturn(transferItemId);
        when(transferItem.getMedicineId()).thenReturn(medicineId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(transferItem));

        MedicineStockTransferBatch transferBatch =
                mock(MedicineStockTransferBatch.class);

        when(transferBatch.getTransferBatchId()).thenReturn(transferBatchId);
        when(transferBatch.getTransferItemId()).thenReturn(transferItemId);
        when(transferBatch.getSourceInventoryId()).thenReturn(sourceInventoryId);
        when(transferBatch.getDispatchedQuantity()).thenReturn(10);
        when(transferBatch.getDestinationInventoryId()).thenReturn(null);
        when(transferBatch.getReceivedQuantity()).thenReturn(0);

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of(transferBatch));

        MedicineInventory sourceInventory =
                mock(MedicineInventory.class);

        when(sourceInventory.getFacilityId()).thenReturn(donorFacilityId);
        when(sourceInventory.getMedicineId()).thenReturn(medicineId);
        when(sourceInventory.getBatchNumber()).thenReturn("BATCH-002");
        when(sourceInventory.getManufacturingDate())
                .thenReturn(java.time.LocalDate.now().minusMonths(2));
        when(sourceInventory.getExpiryDate())
                .thenReturn(java.time.LocalDate.now().plusMonths(10));
        when(sourceInventory.getInventoryClassification())
                .thenReturn(MedicineInventory.CLASSIFICATION_OPERATIONAL);

        when(inventoryRepository.findById(sourceInventoryId))
                .thenReturn(Optional.of(sourceInventory));

        MedicineInventory savedDestinationInventory =
                mock(MedicineInventory.class);

        when(savedDestinationInventory.getInventoryId())
                .thenReturn(destinationInventoryId);

        when(inventoryRepository.findBatchForUpdate(
                recipientFacilityId,
                medicineId,
                "BATCH-002"
        )).thenReturn(Optional.empty());

        when(inventoryRepository.saveAndFlush(any(MedicineInventory.class)))
                .thenReturn(savedDestinationInventory);

        StockTransferReceiptRequest request =
                new StockTransferReceiptRequest();

        StockTransferReceiptRequest.ReceivedBatchItem receivedBatch =
                new StockTransferReceiptRequest.ReceivedBatchItem();

        receivedBatch.setTransferBatchId(transferBatchId);
        receivedBatch.setReceivedQuantity(6);

        request.setBatches(List.of(receivedBatch));
        request.setRemarks("Four units not received");

        when(transferRepository.saveAndFlush(transfer))
                .thenReturn(transfer);

        service.receiveTransfer(transferId, request, userId);

        verify(transferBatch).confirmReceipt(
                destinationInventoryId,
                6
        );

        org.mockito.ArgumentCaptor<List<MedicineStockTransaction>>
                transactionCaptor =
                org.mockito.ArgumentCaptor.forClass(List.class);

        verify(transactionRepository).saveAllAndFlush(
                transactionCaptor.capture()
        );

        List<MedicineStockTransaction> savedTransactions =
                transactionCaptor.getValue();

        assertEquals(1, savedTransactions.size());
        assertEquals(6, savedTransactions.get(0).getQuantity());
        assertEquals(0, savedTransactions.get(0).getPreviousQuantity());
        assertEquals(6, savedTransactions.get(0).getNewQuantity());

        verify(transfer).setStatus("PARTIALLY_RECEIVED");
        verify(transferRepository).saveAndFlush(transfer);
    }
}
