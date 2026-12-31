
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.StockTransferApprovalRequest;
import com.orchestriq.backend.dto.StockTransferDispatchRequest;
import com.orchestriq.backend.dto.StockTransferRequest;
import com.orchestriq.backend.dto.StockTransferResponse;

import com.orchestriq.backend.entity.*;

import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineStockTransferServiceTests {

    private static final UUID HOSPITAL_ADMIN_ROLE_ID =
            UUID.fromString("04eb8cbb-d05c-44cc-872f-79fd1823a26c");

    private static final UUID DISTRICT_ADMIN_ROLE_ID =
            UUID.fromString("5846fdce-e4ec-485f-a4a0-2f234f8cfcd6");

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
    private HealthcareFacilityRepository facilityRepository;

    @Mock
    private MedicineRepository medicineRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private MedicineStockTransferService service;

    private UUID userId;
    private UUID donorFacilityId;
    private UUID recipientFacilityId;
    private UUID medicineId;
    private UUID transferId;
    private UUID transferItemId;

    @BeforeEach
    void setUp() {

        userId = UUID.randomUUID();
        donorFacilityId = UUID.randomUUID();
        recipientFacilityId = UUID.randomUUID();
        medicineId = UUID.randomUUID();
        transferId = UUID.randomUUID();
        transferItemId = UUID.randomUUID();
    }

    // ==========================================
    // 1. AUTHORIZATION TESTS
    // ==========================================

    @Test
    void hospitalAdminCannotCreateRequestForAnotherDestinationFacility() {

        User user = activeUser(
                HOSPITAL_ADMIN_ROLE_ID,
                recipientFacilityId
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        StockTransferRequest request = validRequest();

        request.setDestinationFacilityId(UUID.randomUUID());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createTransferRequest(request, userId)
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                facilityRepository,
                medicineRepository,
                transferRepository,
                itemRepository
        );
    }

    @Test
    void hospitalAdminCannotRequestTransferFromOwnFacility() {

        User user = activeUser(
                HOSPITAL_ADMIN_ROLE_ID,
                recipientFacilityId
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        StockTransferRequest request = validRequest();

        request.setSourceFacilityId(recipientFacilityId);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createTransferRequest(request, userId)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                facilityRepository,
                medicineRepository,
                transferRepository,
                itemRepository
        );
    }

    @Test
    void nonHospitalAdminCannotCreateTransferRequest() {

        User user = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                recipientFacilityId
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createTransferRequest(
                        validRequest(),
                        userId
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                facilityRepository,
                medicineRepository,
                transferRepository,
                itemRepository
        );
    }

    @Test
    void nonDistrictAdminCannotApproveOrRejectTransfer() {

        User user = activeUser(
                HOSPITAL_ADMIN_ROLE_ID,
                recipientFacilityId
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        UUID.randomUUID(),
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                transferRepository,
                itemRepository
        );
    }

    @Test
    void nonPharmacistCannotDispatchTransfer() {

        User user = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(user.getDesignationId())
                .thenReturn(UUID.randomUUID());

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        UUID.randomUUID(),
                        request,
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
                inventoryRepository,
                batchRepository,
                transactionRepository
        );
    }

    // ==========================================
    // 2. SUCCESSFUL REQUEST CREATION
    // ==========================================

    @Test
    void hospitalAdminCanSuccessfullyCreateFacilityToFacilityRequest() {

        User user = activeUser(
                HOSPITAL_ADMIN_ROLE_ID,
                recipientFacilityId
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        HealthcareFacility donor = new HealthcareFacility();
        donor.setStatus("ACTIVE");

        HealthcareFacility recipient = new HealthcareFacility();
        recipient.setStatus("ACTIVE");

        when(facilityRepository.findById(donorFacilityId))
                .thenReturn(Optional.of(donor));

        when(facilityRepository.findById(recipientFacilityId))
                .thenReturn(Optional.of(recipient));

        Medicine medicine = mock(Medicine.class);

        when(medicine.getMedicineId()).thenReturn(medicineId);
        when(medicine.getStatus()).thenReturn("ACTIVE");

        when(medicineRepository.findAllById(any()))
                .thenReturn(List.of(medicine));

        MedicineStockTransfer savedTransfer =
                mock(MedicineStockTransfer.class);

        when(savedTransfer.getTransferId()).thenReturn(transferId);
        when(savedTransfer.getTransferNumber()).thenReturn("TRF-TEST-001");
        when(savedTransfer.getSourceFacilityId())
                .thenReturn(donorFacilityId);
        when(savedTransfer.getDestinationFacilityId())
                .thenReturn(recipientFacilityId);
        when(savedTransfer.getStatus()).thenReturn("REQUESTED");
        when(savedTransfer.getReason())
                .thenReturn("Urgent medicine requirement");
        when(savedTransfer.getRequestedBy()).thenReturn(userId);

        when(transferRepository.saveAndFlush(any(MedicineStockTransfer.class)))
                .thenReturn(savedTransfer);

        MedicineStockTransferItem savedItem =
                mock(MedicineStockTransferItem.class);

        when(savedItem.getTransferItemId()).thenReturn(transferItemId);
        when(savedItem.getMedicineId()).thenReturn(medicineId);
        when(savedItem.getRequestedQuantity()).thenReturn(100);

        when(itemRepository.saveAll(anyList()))
                .thenReturn(List.of(savedItem));

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of());

        StockTransferRequest request = validRequest();

        StockTransferResponse response =
                service.createTransferRequest(request, userId);

        assertNotNull(response);

        assertEquals("REQUESTED", response.getStatus());
        assertEquals(donorFacilityId, response.getSourceFacilityId());
        assertEquals(recipientFacilityId, response.getDestinationFacilityId());
        assertEquals(userId, response.getRequestedBy());
        assertEquals(1, response.getItems().size());

        verify(transferRepository)
                .saveAndFlush(any(MedicineStockTransfer.class));

        verify(itemRepository).saveAll(anyList());
    }

    // ==========================================
    // 3. SUCCESSFUL DISTRICT ADMIN APPROVAL
    // ==========================================

    @Test
    void districtAdminCanApproveTransferWithPartialQuantity() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");
        when(transfer.getTransferId()).thenReturn(transferId);
        when(transfer.getTransferNumber()).thenReturn("TRF-TEST-002");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);
        when(transfer.getDestinationFacilityId())
                .thenReturn(recipientFacilityId);
        when(transfer.getReason()).thenReturn("Urgent medicine requirement");
        when(transfer.getRequestedBy()).thenReturn(UUID.randomUUID());
        when(transfer.getApprovedBy()).thenReturn(userId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId()).thenReturn(transferItemId);
        when(item.getMedicineId()).thenReturn(medicineId);
        when(item.getRequestedQuantity()).thenReturn(100);
        when(item.getApprovedQuantity()).thenReturn(60);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        when(itemRepository.saveAll(anyList()))
                .thenReturn(List.of(item));

        when(transferRepository.saveAndFlush(transfer))
                .thenReturn(transfer);

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of());

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);
        request.setRemarks("Approved based on available stock");

        StockTransferApprovalRequest.ApprovedMedicineItem approvalItem =
                new StockTransferApprovalRequest.ApprovedMedicineItem();

        approvalItem.setTransferItemId(transferItemId);
        approvalItem.setApprovedQuantity(60);

        request.setItems(List.of(approvalItem));

        StockTransferResponse response =
                service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                );

        assertNotNull(response);

        verify(item).approveQuantity(60);

        verify(transfer).setStatus("APPROVED");
        verify(transfer).setApprovedBy(userId);

        verify(itemRepository).saveAll(anyList());
        verify(transferRepository).saveAndFlush(transfer);
    }

    @Test
    void districtAdminCanRejectTransfer() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId())
                .thenReturn(transferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of());

        when(transferRepository.saveAndFlush(transfer))
                .thenReturn(transfer);

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(false);
        request.setRemarks("Insufficient stock at donor facility");

        StockTransferResponse response =
                service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                );

        assertNotNull(response);

        verify(transfer).setStatus("REJECTED");
        verify(transfer).setApprovedBy(userId);
        verify(transfer).setApprovalRemarks(
                "Insufficient stock at donor facility"
        );

        verify(itemRepository).findByTransferId(transferId);
        verify(itemRepository, never()).saveAll(anyList());
    }

    @Test
    void districtAdminCannotApproveAlreadyApprovedTransfer() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(itemRepository, batchRepository);

        verify(transfer, never()).setStatus("APPROVED");

        verify(transferRepository, never())
                .saveAndFlush(any());
    }

    @Test
    void districtAdminCannotRejectAlreadyRejectedTransfer() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REJECTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(false);
        request.setRemarks("Second rejection attempt");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(itemRepository, batchRepository);

        verify(transfer, never()).setStatus("REJECTED");

        verify(transferRepository, never())
                .saveAndFlush(any());
    }

    @Test
    void districtAdminCannotApproveItemFromAnotherTransfer() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem existingItem =
                mock(MedicineStockTransferItem.class);

        UUID existingTransferItemId = UUID.randomUUID();

        when(existingItem.getTransferItemId())
                .thenReturn(existingTransferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(existingItem));

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);

        StockTransferApprovalRequest.ApprovedMedicineItem approvalItem =
                new StockTransferApprovalRequest.ApprovedMedicineItem();

        // This item does not belong to the current transfer.
        approvalItem.setTransferItemId(UUID.randomUUID());
        approvalItem.setApprovedQuantity(50);

        request.setItems(List.of(approvalItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(itemRepository).findByTransferId(transferId);

        verify(itemRepository, never()).saveAll(anyList());

        verify(transfer, never()).setStatus("APPROVED");

        verify(transferRepository, never())
                .saveAndFlush(any());

        verifyNoInteractions(batchRepository);
    }


    @Test
    void districtAdminCannotApproveDuplicateTransferItems() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem firstItem =
                mock(MedicineStockTransferItem.class);

        MedicineStockTransferItem secondItem =
                mock(MedicineStockTransferItem.class);

        UUID firstItemId = UUID.randomUUID();
        UUID secondItemId = UUID.randomUUID();

        when(firstItem.getTransferItemId()).thenReturn(firstItemId);
        when(secondItem.getTransferItemId()).thenReturn(secondItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(firstItem, secondItem));

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);

        StockTransferApprovalRequest.ApprovedMedicineItem firstApproval =
                new StockTransferApprovalRequest.ApprovedMedicineItem();

        firstApproval.setTransferItemId(firstItemId);
        firstApproval.setApprovedQuantity(50);

        StockTransferApprovalRequest.ApprovedMedicineItem duplicateApproval =
                new StockTransferApprovalRequest.ApprovedMedicineItem();

        // Deliberately submit the same transfer item ID twice.
        duplicateApproval.setTransferItemId(firstItemId);
        duplicateApproval.setApprovedQuantity(40);

        request.setItems(List.of(firstApproval, duplicateApproval));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(itemRepository).findByTransferId(transferId);

        verify(itemRepository, never()).saveAll(anyList());

        verify(transfer, never()).setStatus("APPROVED");

        verify(transferRepository, never()).saveAndFlush(any());

        verifyNoInteractions(batchRepository);
    }


    @Test
    void districtAdminCannotSubmitApprovalWithoutDecision() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        // approved is deliberately left null.

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(itemRepository);

        verify(itemRepository, never()).saveAll(anyList());

        verify(transfer, never()).setStatus("APPROVED");
        verify(transfer, never()).setStatus("REJECTED");

        verify(transferRepository, never()).saveAndFlush(any());

        verifyNoInteractions(batchRepository);
    }


    @Test
    void districtAdminCannotApproveTransferWithEmptyItems() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);
        request.setItems(List.of());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(itemRepository).findByTransferId(transferId);

        verify(itemRepository, never()).saveAll(anyList());

        verify(transfer, never()).setStatus("APPROVED");

        verify(transferRepository, never()).saveAndFlush(any());

        verifyNoInteractions(batchRepository);
    }


    @Test
    void districtAdminCannotApproveTransferWithMissingItems() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem firstItem =
                mock(MedicineStockTransferItem.class);

        MedicineStockTransferItem secondItem =
                mock(MedicineStockTransferItem.class);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(firstItem, secondItem));

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);

        StockTransferApprovalRequest.ApprovedMedicineItem approvalItem =
                new StockTransferApprovalRequest.ApprovedMedicineItem();

        approvalItem.setTransferItemId(UUID.randomUUID());
        approvalItem.setApprovedQuantity(50);

        // Only one approval item is supplied for two transfer items.
        request.setItems(List.of(approvalItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(itemRepository).findByTransferId(transferId);

        verify(itemRepository, never()).saveAll(anyList());

        verify(transfer, never()).setStatus("APPROVED");

        verify(transferRepository, never()).saveAndFlush(any());

        verifyNoInteractions(batchRepository);
    }

    @Test
    void pharmacistFromAnotherFacilityCannotDispatchTransfer() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                UUID.randomUUID()
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId())
                .thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                itemRepository,
                inventoryRepository,
                batchRepository,
                transactionRepository
        );
    }

    @Test
    void pharmacistCannotDispatchTransferThatIsNotApproved() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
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
                itemRepository,
                inventoryRepository,
                batchRepository,
                transactionRepository
        );
    }


    @Test
    void pharmacistCannotDispatchAlreadyDispatchedTransferAgain() {

        // Arrange: authenticate an active donor-facility pharmacist.
        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        // Arrange: transfer has already been dispatched.
        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("DISPATCHED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        // Act: attempt to dispatch the same transfer again.
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        // Assert: duplicate dispatch must be rejected.
        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // Assert: no inventory or transaction operations occurred.
        verifyNoInteractions(
                itemRepository,
                inventoryRepository,
                batchRepository,
                transactionRepository
        );

        // Assert: transfer must not be saved or modified again.
        verify(transferRepository, never()).saveAndFlush(any());

        verify(transfer, never()).setStatus("DISPATCHED");
    }

    @Test
    void pharmacistCanSuccessfullyDispatchApprovedTransferUsingFefoBatches() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getTransferId()).thenReturn(transferId);
        when(transfer.getTransferNumber()).thenReturn("TRF-TEST-003");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);
        when(transfer.getDestinationFacilityId())
                .thenReturn(recipientFacilityId);
        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getReason()).thenReturn("Urgent medicine requirement");
        when(transfer.getRequestedBy()).thenReturn(UUID.randomUUID());

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId()).thenReturn(transferItemId);
        when(item.getMedicineId()).thenReturn(medicineId);
        when(item.getRequestedQuantity()).thenReturn(100);
        when(item.getApprovedQuantity()).thenReturn(60);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        // First batch expires earlier and contains 20 units.
        // Second batch contains the remaining 40 units.

        UUID firstInventoryId = UUID.randomUUID();
        UUID secondInventoryId = UUID.randomUUID();

        java.util.concurrent.atomic.AtomicInteger firstQuantity =
                new java.util.concurrent.atomic.AtomicInteger(20);

        java.util.concurrent.atomic.AtomicInteger secondQuantity =
                new java.util.concurrent.atomic.AtomicInteger(50);

        MedicineInventory firstBatch = mock(MedicineInventory.class);

        when(firstBatch.getInventoryId()).thenReturn(firstInventoryId);
        when(firstBatch.getBatchNumber()).thenReturn("BATCH-EARLIER");
        when(firstBatch.getInventoryClassification())
                .thenReturn(MedicineInventory.CLASSIFICATION_OPERATIONAL);
        when(firstBatch.getAvailableQuantity())
                .thenAnswer(invocation -> firstQuantity.get());

        doAnswer(invocation -> {
            Integer deduction = invocation.getArgument(0);
            firstQuantity.addAndGet(-deduction);
            return null;
        }).when(firstBatch).deductStock(any());

        MedicineInventory secondBatch = mock(MedicineInventory.class);

        when(secondBatch.getInventoryId()).thenReturn(secondInventoryId);
        when(secondBatch.getBatchNumber()).thenReturn("BATCH-LATER");
        when(secondBatch.getInventoryClassification())
                .thenReturn(MedicineInventory.CLASSIFICATION_OPERATIONAL);
        when(secondBatch.getAvailableQuantity())
                .thenAnswer(invocation -> secondQuantity.get());

        doAnswer(invocation -> {
            Integer deduction = invocation.getArgument(0);
            secondQuantity.addAndGet(-deduction);
            return null;
        }).when(secondBatch).deductStock(any());

        // Repository returns eligible batches in FEFO order.
        when(inventoryRepository.findAvailableBatchesForUpdate(
                eq(donorFacilityId),
                eq(medicineId),
                any(java.time.LocalDate.class)
        )).thenReturn(List.of(firstBatch, secondBatch));

        when(inventoryRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(batchRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(transactionRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(batchRepository.findByTransferItemId(transferItemId))
                .thenReturn(List.of());

        when(transferRepository.saveAndFlush(transfer))
                .thenReturn(transfer);

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        request.setRemarks("Dispatching approved medicine quantity");

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(transferItemId);
        dispatchItem.setDispatchedQuantity(60);

        request.setItems(List.of(dispatchItem));

        StockTransferResponse response =
                service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                );

        assertNotNull(response);

        // Verify stock was deducted from both batches.
        assertEquals(0, firstQuantity.get());
        assertEquals(10, secondQuantity.get());

        verify(firstBatch).deductStock(20);
        verify(secondBatch).deductStock(40);

        // Verify inventory updates were persisted.
        verify(inventoryRepository).saveAllAndFlush(anyList());

        // Verify two transfer batch allocation records were created.
        org.mockito.ArgumentCaptor<List<MedicineStockTransferBatch>>
                batchCaptor =
                org.mockito.ArgumentCaptor.forClass(List.class);

        verify(batchRepository).saveAllAndFlush(batchCaptor.capture());

        List<MedicineStockTransferBatch> savedBatches =
                batchCaptor.getValue();

        assertEquals(2, savedBatches.size());

        assertEquals(
                firstInventoryId,
                savedBatches.get(0).getSourceInventoryId()
        );

        assertEquals(
                20,
                savedBatches.get(0).getDispatchedQuantity()
        );

        assertEquals(
                secondInventoryId,
                savedBatches.get(1).getSourceInventoryId()
        );

        assertEquals(
                40,
                savedBatches.get(1).getDispatchedQuantity()
        );

        // Verify two STOCK_OUT audit transactions were saved.
        org.mockito.ArgumentCaptor<List<MedicineStockTransaction>>
                transactionCaptor =
                org.mockito.ArgumentCaptor.forClass(List.class);

        verify(transactionRepository)
                .saveAllAndFlush(transactionCaptor.capture());

        List<MedicineStockTransaction> savedTransactions =
                transactionCaptor.getValue();

        assertEquals(2, savedTransactions.size());

        assertEquals(
                "STOCK_OUT",
                savedTransactions.get(0).getTransactionType()
        );

        assertEquals(
                20,
                savedTransactions.get(0).getQuantity()
        );

        assertEquals(
                20,
                savedTransactions.get(0).getPreviousQuantity()
        );

        assertEquals(
                0,
                savedTransactions.get(0).getNewQuantity()
        );

        assertEquals(
                MedicineStockTransaction.ORIGIN_TRANSFER,
                savedTransactions.get(0).getMovementOrigin()
        );

        assertEquals(
                "STOCK_OUT",
                savedTransactions.get(1).getTransactionType()
        );

        assertEquals(
                40,
                savedTransactions.get(1).getQuantity()
        );

        assertEquals(
                50,
                savedTransactions.get(1).getPreviousQuantity()
        );

        assertEquals(
                10,
                savedTransactions.get(1).getNewQuantity()
        );

        assertEquals(
                MedicineStockTransaction.ORIGIN_TRANSFER,
                savedTransactions.get(1).getMovementOrigin()
        );

        assertEquals(
                firstInventoryId,
                savedTransactions.get(0).getInventoryId()
        );

        // Verify transfer status and dispatch attribution.
        verify(transfer).setStatus("DISPATCHED");
        verify(transfer).setDispatchedBy(userId);
        verify(transfer).setDispatchRemarks(
                "Dispatching approved medicine quantity"
        );

        verify(transferRepository).saveAndFlush(transfer);
    }


    @Test
    void districtAdminCannotApproveZeroQuantity() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId()).thenReturn(transferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        doThrow(new IllegalArgumentException(
                "Approved quantity must be greater than zero"
        )).when(item).approveQuantity(0);

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);

        StockTransferApprovalRequest.ApprovedMedicineItem approvalItem =
                new StockTransferApprovalRequest.ApprovedMedicineItem();

        approvalItem.setTransferItemId(transferItemId);
        approvalItem.setApprovedQuantity(0);

        request.setItems(List.of(approvalItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(item).approveQuantity(0);

        verify(itemRepository, never()).saveAll(anyList());

        verify(transfer, never()).setStatus("APPROVED");

        verify(transferRepository, never()).saveAndFlush(any());

        verifyNoInteractions(batchRepository);
    }


    @Test
    void districtAdminCannotApproveQuantityGreaterThanRequested() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("REQUESTED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId()).thenReturn(transferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        doThrow(new IllegalArgumentException(
                "Approved quantity cannot exceed requested quantity"
        )).when(item).approveQuantity(101);

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);

        StockTransferApprovalRequest.ApprovedMedicineItem approvalItem =
                new StockTransferApprovalRequest.ApprovedMedicineItem();

        approvalItem.setTransferItemId(transferItemId);
        approvalItem.setApprovedQuantity(101);

        request.setItems(List.of(approvalItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(item).approveQuantity(101);

        verify(itemRepository, never()).saveAll(anyList());

        verify(transfer, never()).setStatus("APPROVED");

        verify(transferRepository, never()).saveAndFlush(any());

        verifyNoInteractions(batchRepository);
    }


    @Test
    void pharmacistCannotDispatchTransferWithEmptyItems() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        request.setItems(List.of());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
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
                itemRepository,
                inventoryRepository,
                batchRepository,
                transactionRepository
        );

        verify(transfer, never()).setStatus("DISPATCHED");

        verify(transferRepository, never()).saveAndFlush(any());
    }


    @Test
    void pharmacistCannotDispatchItemFromAnotherTransfer() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem existingItem =
                mock(MedicineStockTransferItem.class);

        UUID existingItemId = UUID.randomUUID();

        when(existingItem.getTransferItemId())
                .thenReturn(existingItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(existingItem));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        // This item does not belong to the current transfer.
        dispatchItem.setTransferItemId(UUID.randomUUID());
        dispatchItem.setDispatchedQuantity(50);

        request.setItems(List.of(dispatchItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(itemRepository).findByTransferId(transferId);

        verifyNoInteractions(
                inventoryRepository,
                batchRepository,
                transactionRepository
        );

        verify(transfer, never()).setStatus("DISPATCHED");

        verify(transferRepository, never()).saveAndFlush(any());
    }


    @Test
    void pharmacistCannotDispatchWhenTransferItemsAreMissingFromRequest() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem firstItem =
                mock(MedicineStockTransferItem.class);

        MedicineStockTransferItem secondItem =
                mock(MedicineStockTransferItem.class);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(firstItem, secondItem));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(UUID.randomUUID());
        dispatchItem.setDispatchedQuantity(50);

        // Only one dispatch item is supplied for two transfer items.
        request.setItems(List.of(dispatchItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(itemRepository).findByTransferId(transferId);

        verifyNoInteractions(
                inventoryRepository,
                batchRepository,
                transactionRepository
        );

        verify(transfer, never()).setStatus("DISPATCHED");

        verify(transferRepository, never()).saveAndFlush(any());
    }



    @Test
    void pharmacistCannotDispatchTransferWhenDonorStockIsInsufficient() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId()).thenReturn(transferItemId);
        when(item.getMedicineId()).thenReturn(medicineId);
        when(item.getApprovedQuantity()).thenReturn(60);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        // Donor has only 50 available units, but 60 are approved.
        MedicineInventory availableBatch =
                mock(MedicineInventory.class);

        when(availableBatch.getAvailableQuantity()).thenReturn(50);

        when(inventoryRepository.findAvailableBatchesForUpdate(
                eq(donorFacilityId),
                eq(medicineId),
                any(java.time.LocalDate.class)
        )).thenReturn(List.of(availableBatch));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(transferItemId);
        dispatchItem.setDispatchedQuantity(60);

        request.setItems(List.of(dispatchItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // Stock must not be deducted.
        verify(availableBatch, never()).deductStock(any());

        // No inventory or transfer batch records may be saved.
        verify(inventoryRepository, never()).saveAllAndFlush(anyList());
        verify(batchRepository, never()).saveAllAndFlush(anyList());

        // No stock transactions may be recorded.
        verify(transactionRepository, never()).saveAllAndFlush(anyList());

        // Transfer must not be marked as dispatched.
        verify(transfer, never()).setStatus("DISPATCHED");
        verify(transferRepository, never()).saveAndFlush(any());
    }

    @Test
    void pharmacistCannotDispatchQuantityDifferentFromApprovedQuantity() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        // Important: the item ID must match the dispatch request.
        when(item.getTransferItemId())
                .thenReturn(transferItemId);

        // Approved quantity is 60.
        when(item.getApprovedQuantity())
                .thenReturn(60);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(transferItemId);

        // Pharmacist attempts to dispatch 50 instead of 60.
        dispatchItem.setDispatchedQuantity(50);

        request.setItems(List.of(dispatchItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // Verify that inventory lookup never happens.
        verifyNoInteractions(
                inventoryRepository,
                batchRepository,
                transactionRepository
        );

        // Verify that transfer is not marked as dispatched.
        verify(transfer, never()).setStatus("DISPATCHED");

        verify(transferRepository, never()).saveAndFlush(any());
    }

    @Test
    void pharmacistCannotDispatchAlreadyDispatchedTransfer() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus())
                .thenReturn("DISPATCHED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // No stock lookup or deduction should happen.
        verifyNoInteractions(
                itemRepository,
                inventoryRepository,
                batchRepository,
                transactionRepository
        );

        // Transfer must not be saved or modified again.
        verify(transfer, never()).setStatus("DISPATCHED");

        verify(transferRepository, never())
                .saveAndFlush(any());
    }


    @Test
    void inactiveUserCannotCreateTransferRequest() {

        User inactiveUser = mock(User.class);

        when(inactiveUser.getStatus()).thenReturn("INACTIVE");

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(inactiveUser));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createTransferRequest(
                        validRequest(),
                        userId
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                facilityRepository,
                medicineRepository,
                transferRepository,
                itemRepository
        );
    }


    @Test
    void districtAdminCannotApproveNonexistentTransfer() {

        User districtAdmin = activeUser(
                DISTRICT_ADMIN_ROLE_ID,
                null
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.empty());

        StockTransferApprovalRequest request =
                new StockTransferApprovalRequest();

        request.setApproved(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.approveOrRejectTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(transferRepository).findByTransferIdForUpdate(transferId);

        verifyNoInteractions(
                itemRepository,
                batchRepository
        );
    }


    @Test
    void pharmacistCannotDispatchNonexistentTransfer() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.empty());

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(transferRepository).findByTransferIdForUpdate(transferId);

        verifyNoInteractions(
                itemRepository,
                inventoryRepository,
                batchRepository,
                transactionRepository
        );
    }


    @Test
    void pharmacistCannotDispatchZeroQuantity() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId()).thenReturn(transferItemId);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(transferItemId);
        dispatchItem.setDispatchedQuantity(0);

        request.setItems(List.of(dispatchItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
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
                batchRepository,
                transactionRepository
        );

        verify(transfer, never()).setStatus("DISPATCHED");

        verify(transferRepository, never()).saveAndFlush(any());
    }


    @Test
    void pharmacistCannotDispatchItemWithoutApprovedQuantity() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId()).thenReturn(transferItemId);

        // No approved quantity is assigned to this item.
        when(item.getApprovedQuantity()).thenReturn(null);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(transferItemId);
        dispatchItem.setDispatchedQuantity(50);

        request.setItems(List.of(dispatchItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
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
                batchRepository,
                transactionRepository
        );

        verify(transfer, never()).setStatus("DISPATCHED");

        verify(transferRepository, never()).saveAndFlush(any());
    }


    @Test
    void pharmacistCannotDispatchTransferWithoutMedicineItems() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getStatus()).thenReturn("APPROVED");
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of());

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(transferItemId);
        dispatchItem.setDispatchedQuantity(50);

        request.setItems(List.of(dispatchItem));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(itemRepository).findByTransferId(transferId);

        verifyNoInteractions(
                inventoryRepository,
                batchRepository,
                transactionRepository
        );

        verify(transfer, never()).setStatus("DISPATCHED");

        verify(transferRepository, never()).saveAndFlush(any());
    }



    @Test
    void pharmacistCannotCompleteDispatchWhenStockTransactionPersistenceFails() {

        User pharmacist = activeUser(
                HOSPITAL_STAFF_ROLE_ID,
                donorFacilityId
        );

        when(pharmacist.getDesignationId())
                .thenReturn(PHARMACIST_DESIGNATION_ID);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(pharmacist));

        MedicineStockTransfer transfer =
                mock(MedicineStockTransfer.class);

        when(transfer.getTransferId()).thenReturn(transferId);
        when(transfer.getSourceFacilityId()).thenReturn(donorFacilityId);
        when(transfer.getStatus()).thenReturn("APPROVED");

        when(transferRepository.findByTransferIdForUpdate(transferId))
                .thenReturn(Optional.of(transfer));

        MedicineStockTransferItem item =
                mock(MedicineStockTransferItem.class);

        when(item.getTransferItemId()).thenReturn(transferItemId);
        when(item.getMedicineId()).thenReturn(medicineId);
        when(item.getApprovedQuantity()).thenReturn(60);

        when(itemRepository.findByTransferId(transferId))
                .thenReturn(List.of(item));

        UUID inventoryId = UUID.randomUUID();

        java.util.concurrent.atomic.AtomicInteger availableQuantity =
                new java.util.concurrent.atomic.AtomicInteger(100);

        MedicineInventory inventory =
                mock(MedicineInventory.class);

        when(inventory.getInventoryId()).thenReturn(inventoryId);
        when(inventory.getBatchNumber()).thenReturn("BATCH-ATOMICITY");
        when(inventory.getInventoryClassification())
                .thenReturn(MedicineInventory.CLASSIFICATION_OPERATIONAL);
        when(inventory.getAvailableQuantity())
                .thenAnswer(invocation -> availableQuantity.get());

        doAnswer(invocation -> {
            Integer deduction = invocation.getArgument(0);
            availableQuantity.addAndGet(-deduction);
            return null;
        }).when(inventory).deductStock(any());

        when(inventoryRepository.findAvailableBatchesForUpdate(
                eq(donorFacilityId),
                eq(medicineId),
                any(java.time.LocalDate.class)
        )).thenReturn(List.of(inventory));

        when(inventoryRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(batchRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(transactionRepository.saveAllAndFlush(anyList()))
                .thenThrow(new RuntimeException(
                        "Simulated stock transaction persistence failure"
                ));

        StockTransferDispatchRequest request =
                new StockTransferDispatchRequest();

        StockTransferDispatchRequest.DispatchItem dispatchItem =
                new StockTransferDispatchRequest.DispatchItem();

        dispatchItem.setTransferItemId(transferItemId);
        dispatchItem.setDispatchedQuantity(60);

        request.setItems(List.of(dispatchItem));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> service.dispatchTransfer(
                        transferId,
                        request,
                        userId
                )
        );

        assertEquals(
                "Simulated stock transaction persistence failure",
                exception.getMessage()
        );

        // Verify that the inventory deduction was attempted.
        verify(inventory).deductStock(60);

        // Verify that inventory and transfer batch persistence were attempted.
        verify(inventoryRepository).saveAllAndFlush(anyList());
        verify(batchRepository).saveAllAndFlush(anyList());

        // Verify that stock transaction persistence was attempted.
        verify(transactionRepository).saveAllAndFlush(anyList());

        // Transfer must not be marked as dispatched after the failure.
        verify(transfer, never()).setStatus("DISPATCHED");

        // Transfer must not be saved after the failure.
        verify(transferRepository, never()).saveAndFlush(transfer);
    }


    // ==========================================
    // COMMON TEST HELPERS
    // ==========================================

    private User activeUser(UUID roleId, UUID facilityId) {

        User user = mock(User.class);

        lenient().when(user.getStatus()).thenReturn("ACTIVE");
        lenient().when(user.getRoleId()).thenReturn(roleId);
        lenient().when(user.getFacilityId()).thenReturn(facilityId);

        return user;
    }

    private StockTransferRequest validRequest() {

        StockTransferRequest request =
                new StockTransferRequest();

        request.setSourceFacilityId(donorFacilityId);
        request.setReason("Urgent medicine requirement");

        StockTransferRequest.TransferMedicineItem item =
                new StockTransferRequest.TransferMedicineItem();

        item.setMedicineId(medicineId);
        item.setRequestedQuantity(100);

        request.setItems(List.of(item));

        return request;
    }
}
