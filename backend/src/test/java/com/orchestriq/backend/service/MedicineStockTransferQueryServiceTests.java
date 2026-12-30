
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineStockTransfer;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineStockTransferBatchRepository;
import com.orchestriq.backend.repository.MedicineStockTransferItemRepository;
import com.orchestriq.backend.repository.MedicineStockTransferRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MedicineStockTransferQueryServiceTests {

    private static final UUID DISTRICT_ADMIN_ROLE_ID =
            UUID.fromString("5846fdce-e4ec-485f-a4a0-2f234f8cfcd6");

    private static final UUID HOSPITAL_ADMIN_ROLE_ID =
            UUID.fromString("04eb8cbb-d05c-44cc-872f-79fd1823a26c");

    private static final UUID HOSPITAL_STAFF_ROLE_ID =
            UUID.fromString("224e0eda-ad7b-474d-9251-f6d91b73dc92");

    private MedicineStockTransferRepository transferRepository;
    private MedicineStockTransferItemRepository itemRepository;
    private MedicineStockTransferBatchRepository batchRepository;
    private MedicineInventoryRepository inventoryRepository;
    private UserRepository userRepository;

    private MedicineStockTransferQueryService queryService;

    private UUID userId;
    private UUID facilityId;

    @BeforeEach
    void setUp() {

        transferRepository = mock(MedicineStockTransferRepository.class);
        itemRepository = mock(MedicineStockTransferItemRepository.class);
        batchRepository = mock(MedicineStockTransferBatchRepository.class);
        inventoryRepository = mock(MedicineInventoryRepository.class);
        userRepository = mock(UserRepository.class);

        queryService = new MedicineStockTransferQueryService(
                transferRepository,
                itemRepository,
                batchRepository,
                inventoryRepository,
                userRepository
        );

        userId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
    }

    @Test
    void districtAdminCanViewTransferHistory() {

        User districtAdmin = createUser(
                DISTRICT_ADMIN_ROLE_ID,
                null,
                "ACTIVE"
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        when(transferRepository.findAll())
                .thenReturn(new java.util.ArrayList<>());

        List<?> result = queryService.getTransferHistory(userId);

        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(transferRepository).findAll();
        verify(transferRepository, never())
                .findBySourceFacilityId(any());
        verify(transferRepository, never())
                .findByDestinationFacilityId(any());
    }

    @Test
    void facilityUserCanViewIncomingAndOutgoingTransferHistory() {

        User hospitalAdmin = createUser(
                HOSPITAL_ADMIN_ROLE_ID,
                facilityId,
                "ACTIVE"
        );

        MedicineStockTransfer outgoing = mock(MedicineStockTransfer.class);
        MedicineStockTransfer incoming = mock(MedicineStockTransfer.class);

        when(outgoing.getTransferId()).thenReturn(UUID.randomUUID());
        when(incoming.getTransferId()).thenReturn(UUID.randomUUID());

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(hospitalAdmin));

        when(transferRepository.findBySourceFacilityId(facilityId))
                .thenReturn(List.of(outgoing));

        when(transferRepository.findByDestinationFacilityId(facilityId))
                .thenReturn(List.of(incoming));

        when(itemRepository.findByTransferId(any()))
                .thenReturn(List.of());

        List<?> result = queryService.getTransferHistory(userId);

        assertEquals(2, result.size());

        verify(transferRepository).findBySourceFacilityId(facilityId);
        verify(transferRepository).findByDestinationFacilityId(facilityId);
        verify(transferRepository, never()).findAll();
    }

    @Test
    void unrelatedFacilityUserCannotViewTransferDetails() {

        UUID anotherFacilityId = UUID.randomUUID();
        UUID transferId = UUID.randomUUID();

        User hospitalStaff = createUser(
                HOSPITAL_STAFF_ROLE_ID,
                facilityId,
                "ACTIVE"
        );

        MedicineStockTransfer transfer = mock(MedicineStockTransfer.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(hospitalStaff));

        when(transferRepository.findById(transferId))
                .thenReturn(Optional.of(transfer));

        when(transfer.getSourceFacilityId())
                .thenReturn(anotherFacilityId);

        when(transfer.getDestinationFacilityId())
                .thenReturn(UUID.randomUUID());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> queryService.getTransferDetails(transferId, userId)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());

        verify(itemRepository, never()).findByTransferId(any());
    }

    @Test
    void inactiveUserCannotViewTransferInformation() {

        User inactiveUser = createUser(
                HOSPITAL_ADMIN_ROLE_ID,
                facilityId,
                "INACTIVE"
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(inactiveUser));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> queryService.getTransferHistory(userId)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());

        verifyNoInteractions(transferRepository);
    }

    @Test
    void unauthorizedRoleCannotViewTransferHistory() {

        UUID unauthorizedRoleId = UUID.randomUUID();

        User user = createUser(
                unauthorizedRoleId,
                facilityId,
                "ACTIVE"
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> queryService.getTransferHistory(userId)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());

        verifyNoInteractions(transferRepository);
    }

    @Test
    void missingTransferReturnsNotFound() {

        UUID transferId = UUID.randomUUID();

        User districtAdmin = createUser(
                DISTRICT_ADMIN_ROLE_ID,
                null,
                "ACTIVE"
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(districtAdmin));

        when(transferRepository.findById(transferId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> queryService.getTransferDetails(transferId, userId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(itemRepository);
    }

    private User createUser(
            UUID roleId,
            UUID assignedFacilityId,
            String status) {

        User user = User.create(
                "Test User",
                "test@example.com",
                "test-password-hash",
                roleId,
                null,
                assignedFacilityId,
                null
        );

        if (!"ACTIVE".equalsIgnoreCase(status)) {
            user.changeStatus(status);
        }

        return user;
    }
}
