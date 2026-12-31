
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.StockTransferDispatchRequest;
import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineStockTransfer;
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
        "spring.datasource.url=jdbc:h2:mem:orchestriq_dispatch_rollback_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1vcmNoZXN0cmlxLWFwcC10ZXN0LTEyMzQ1Njc4OTA=",
        "app.jwt.expiration-ms=900000"
})
class MedicineStockTransferDispatchRollbackIntegrationTests {

    private static final UUID HOSPITAL_STAFF_ROLE_ID =
            UUID.fromString("224e0eda-ad7b-474d-9251-f6d91b73dc92");

    private static final UUID PHARMACIST_DESIGNATION_ID =
            UUID.fromString("ee64b755-5c26-4354-b6ec-0e348b626107");

    @Autowired
    private MedicineStockTransferService transferService;

    @Autowired
    private MedicineStockTransferRepository transferRepository;

    @Autowired
    private MedicineStockTransferItemRepository transferItemRepository;

    @Autowired
    private MedicineStockTransferBatchRepository transferBatchRepository;

    @Autowired
    private MedicineInventoryRepository inventoryRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private MedicineStockTransactionRepository transactionRepository;

    @Test
    void dispatchMustRollbackInventoryAndTransferBatchesWhenTransactionPersistenceFails() {

        // Arrange: create independent test identifiers.
        UUID userId = UUID.randomUUID();
        UUID donorFacilityId = UUID.randomUUID();
        UUID recipientFacilityId = UUID.randomUUID();
        UUID medicineId = UUID.randomUUID();

        // Arrange: create an approved transfer.
        MedicineStockTransfer transfer = MedicineStockTransfer.create(
                "TRF-ROLLBACK-" + UUID.randomUUID(),
                donorFacilityId,
                recipientFacilityId,
                "Dispatch rollback integration test",
                userId
        );

        transfer.setStatus("APPROVED");
        transfer = transferRepository.saveAndFlush(transfer);

        UUID transferId = transfer.getTransferId();

        // Arrange: create an approved transfer item.
        MedicineStockTransferItem transferItem =
                MedicineStockTransferItem.create(
                        transferId,
                        medicineId,
                        10
                );

        transferItem.approveQuantity(10);
        transferItem = transferItemRepository.saveAndFlush(transferItem);

        UUID transferItemId = transferItem.getTransferItemId();

        // Arrange: create donor inventory with 20 available units.
        MedicineInventory inventory = MedicineInventory.create(
                donorFacilityId,
                medicineId,
                "BATCH-ROLLBACK",
                LocalDate.now().minusMonths(2),
                LocalDate.now().plusMonths(10),
                20,
                MedicineInventory.CLASSIFICATION_OPERATIONAL,
                userId
        );

        inventory = inventoryRepository.saveAndFlush(inventory);

        UUID inventoryId = inventory.getInventoryId();

        // Arrange: authenticate an active donor-facility pharmacist.
        User pharmacist = mock(User.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        when(pharmacist.getStatus()).thenReturn("ACTIVE");
        when(pharmacist.getRoleId()).thenReturn(HOSPITAL_STAFF_ROLE_ID);
        when(pharmacist.getDesignationId()).thenReturn(PHARMACIST_DESIGNATION_ID);
        when(pharmacist.getFacilityId()).thenReturn(donorFacilityId);

        // Arrange: deliberately fail stock transaction persistence.
        doThrow(new RuntimeException("Simulated stock transaction persistence failure"))
                .when(transactionRepository)
                .saveAllAndFlush(anyList());

        // Arrange: prepare the dispatch request.
        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(transferItemId);
        dispatchItem.setDispatchedQuantity(10);

        request.setItems(List.of(dispatchItem));
        request.setRemarks("Testing transactional rollback");

        // Act + Assert: dispatch must fail at transaction persistence.
        assertThrows(
                RuntimeException.class,
                () -> transferService.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        // Assert: transaction persistence was attempted.
        verify(transactionRepository, times(1))
                .saveAllAndFlush(anyList());

        // Assert: reload inventory from the database.
        MedicineInventory reloadedInventory =
                inventoryRepository.findById(inventoryId).orElseThrow();

        assertEquals(20, reloadedInventory.getAvailableQuantity());
        assertEquals(20, reloadedInventory.getReceivedQuantity());

        // Assert: no transfer batch allocation was committed.
        assertTrue(
                transferBatchRepository
                        .findByTransferItemId(transferItemId)
                        .isEmpty()
        );

        // Assert: transfer must remain APPROVED.
        MedicineStockTransfer reloadedTransfer =
                transferRepository.findById(transferId).orElseThrow();

        assertEquals("APPROVED", reloadedTransfer.getStatus());
    }
}
