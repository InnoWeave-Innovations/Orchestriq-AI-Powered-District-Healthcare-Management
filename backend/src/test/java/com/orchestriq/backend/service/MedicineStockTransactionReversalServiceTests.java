
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.MedicineStockTransaction;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Medicine;

import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineRepository;
import com.orchestriq.backend.repository.MedicineStockTransactionRepository;
import com.orchestriq.backend.repository.UserRepository;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineStockTransactionReversalServiceTests {

    private static final UUID DISTRICT_ADMIN_ROLE =
            UUID.fromString("5846fdce-e4ec-485f-a4a0-2f234f8cfcd6");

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
    private MedicineStockTransactionReversalService reversalService;

    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
    }

    @Test
    void shouldRejectUnauthorizedUser() {

        User user = mock(User.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(user.getStatus()).thenReturn("ACTIVE");
        when(user.getRoleId()).thenReturn(UUID.randomUUID());

        assertThrows(
                AccessDeniedException.class,
                () -> reversalService.reverseTransaction(
                        UUID.randomUUID(),
                        userId,
                        "Incorrect stock entry"
                )
        );

        verifyNoInteractions(transactionRepository);
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void shouldRejectReversalOfAnAlreadyReversedTransaction() {

        User user = mock(User.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(user.getStatus()).thenReturn("ACTIVE");
        when(user.getRoleId()).thenReturn(DISTRICT_ADMIN_ROLE);

        UUID originalId = UUID.randomUUID();

        MedicineStockTransaction original =
                mock(MedicineStockTransaction.class);

        when(transactionRepository.findById(originalId))
                .thenReturn(Optional.of(original));

        when(original.getReversesTransactionId())
                .thenReturn(UUID.randomUUID());

        assertThrows(
                IllegalArgumentException.class,
                () -> reversalService.reverseTransaction(
                        originalId,
                        userId,
                        "Attempt to reverse a reversal"
                )
        );

        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void shouldRejectGenericTransferReversal() {

        User user = mock(User.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(user.getStatus()).thenReturn("ACTIVE");
        when(user.getRoleId()).thenReturn(DISTRICT_ADMIN_ROLE);

        UUID originalId = UUID.randomUUID();

        MedicineStockTransaction original =
                mock(MedicineStockTransaction.class);

        when(transactionRepository.findById(originalId))
                .thenReturn(Optional.of(original));

        when(original.getMovementOrigin())
                .thenReturn(MedicineStockTransaction.ORIGIN_TRANSFER);

        assertThrows(
                IllegalArgumentException.class,
                () -> reversalService.reverseTransaction(
                        originalId,
                        userId,
                        "Incorrect transfer"
                )
        );

        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void shouldRejectMissingOriginalTransaction() {

        User user = mock(User.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(user.getStatus()).thenReturn("ACTIVE");
        when(user.getRoleId()).thenReturn(DISTRICT_ADMIN_ROLE);

        UUID originalId = UUID.randomUUID();

        when(transactionRepository.findById(originalId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> reversalService.reverseTransaction(
                        originalId,
                        userId,
                        "Incorrect stock entry"
                )
        );
    }

    @Test
    void shouldRejectMissingReversalReason() {

        assertThrows(
                IllegalArgumentException.class,
                () -> reversalService.reverseTransaction(
                        UUID.randomUUID(),
                        userId,
                        " "
                )
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldSuccessfullyReverseStockReceipt() {

        UUID originalId = UUID.randomUUID();
        UUID inventoryId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        UUID medicineId = UUID.randomUUID();

        User user = mock(User.class);

        MedicineStockTransaction original =
                mock(MedicineStockTransaction.class);

        MedicineInventory inventory =
                mock(MedicineInventory.class);

        HealthcareFacility facility =
                mock(HealthcareFacility.class);

        Medicine medicine = mock(Medicine.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(user.getStatus()).thenReturn("ACTIVE");
        when(user.getRoleId()).thenReturn(DISTRICT_ADMIN_ROLE);

        when(transactionRepository.findById(originalId))
                .thenReturn(Optional.of(original));

        when(original.getReversesTransactionId()).thenReturn(null);
        when(original.getMovementOrigin())
                .thenReturn(MedicineStockTransaction.ORIGIN_RECEIPT);
        when(original.getTransactionPurpose())
                .thenReturn(MedicineStockTransaction.PURPOSE_RECEIPT);

        when(original.getTransactionType()).thenReturn("STOCK_IN");
        when(original.getInventoryId()).thenReturn(inventoryId);
        when(original.getQuantity()).thenReturn(10);
        when(original.getReferenceNumber()).thenReturn("RCPT-001");
        when(original.getLedgerSequence()).thenReturn(1L);

        when(inventoryRepository.findByIdForUpdate(inventoryId))
                .thenReturn(Optional.of(inventory));

        when(inventory.getInventoryId()).thenReturn(inventoryId);

        // Ledger validation, receipt provenance, before/after balances.
        when(inventory.getAvailableQuantity())
                .thenReturn(10, 10, 10, 0);

        when(inventory.getFacilityId()).thenReturn(facilityId);
        when(inventory.getMedicineId()).thenReturn(medicineId);

        when(inventory.getInventoryClassification())
                .thenReturn(MedicineInventory.CLASSIFICATION_OPERATIONAL);

        when(inventoryRepository.saveAndFlush(inventory))
                .thenReturn(inventory);

        when(transactionRepository
                .findByInventoryIdOrderByLedgerSequenceAsc(inventoryId))
                .thenReturn(List.of(original));

        when(original.getPreviousQuantity()).thenReturn(0);
        when(original.getNewQuantity()).thenReturn(10);

        when(transactionRepository.existsByReversesTransactionId(originalId))
                .thenReturn(false);

        when(facilityRepository.findById(facilityId))
                .thenReturn(Optional.of(facility));

        when(facility.getStatus()).thenReturn("ACTIVE");

        when(medicineRepository.findById(medicineId))
                .thenReturn(Optional.of(medicine));

        when(medicine.getStatus()).thenReturn("ACTIVE");

        when(transactionRepository.saveAndFlush(
                any(MedicineStockTransaction.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        MedicineStockTransaction reversal =
                reversalService.reverseTransaction(
                        originalId,
                        userId,
                        "Incorrect receipt entry"
                );

        assertNotNull(reversal);

        assertEquals("STOCK_OUT", reversal.getTransactionType());
        assertEquals(10, reversal.getQuantity());
        assertEquals(10, reversal.getPreviousQuantity());
        assertEquals(0, reversal.getNewQuantity());

        assertEquals(
                MedicineStockTransaction.PURPOSE_RECEIPT,
                reversal.getTransactionPurpose()
        );

        assertEquals(
                originalId,
                reversal.getReversesTransactionId()
        );

        assertNotNull(reversal.getTransactionDate());

        verify(inventory).deductStock(10);
        verify(inventoryRepository).saveAndFlush(inventory);
    }

    @Test
    void shouldSuccessfullyReverseConsumption() {

        UUID originalId = UUID.randomUUID();
        UUID inventoryId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        UUID medicineId = UUID.randomUUID();

        User user = mock(User.class);

        MedicineStockTransaction original =
                mock(MedicineStockTransaction.class);

        MedicineInventory inventory =
                mock(MedicineInventory.class);

        HealthcareFacility facility =
                mock(HealthcareFacility.class);

        Medicine medicine = mock(Medicine.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(user.getStatus()).thenReturn("ACTIVE");
        when(user.getRoleId()).thenReturn(DISTRICT_ADMIN_ROLE);

        when(transactionRepository.findById(originalId))
                .thenReturn(Optional.of(original));

        when(original.getReversesTransactionId()).thenReturn(null);

        when(original.getMovementOrigin())
                .thenReturn(MedicineStockTransaction.ORIGIN_CONSUMPTION);

        when(original.getTransactionPurpose())
                .thenReturn(MedicineStockTransaction.PURPOSE_CONSUMPTION);

        when(original.getTransactionType()).thenReturn("STOCK_OUT");
        when(original.getInventoryId()).thenReturn(inventoryId);
        when(original.getQuantity()).thenReturn(4);
        when(original.getReferenceNumber()).thenReturn("ISSUE-001");
        when(original.getLedgerSequence()).thenReturn(1L);

        when(inventoryRepository.findByIdForUpdate(inventoryId))
                .thenReturn(Optional.of(inventory));

        when(inventory.getInventoryId()).thenReturn(inventoryId);

        when(inventory.getAvailableQuantity())
                .thenReturn(6, 6, 10);

        when(inventory.getFacilityId()).thenReturn(facilityId);
        when(inventory.getMedicineId()).thenReturn(medicineId);

        when(inventory.getInventoryClassification())
                .thenReturn(MedicineInventory.CLASSIFICATION_OPERATIONAL);

        when(inventory.getExpiryDate()).thenReturn(
                LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(30)
        );

        when(inventoryRepository.saveAndFlush(inventory))
                .thenReturn(inventory);

        when(transactionRepository
                .findByInventoryIdOrderByLedgerSequenceAsc(inventoryId))
                .thenReturn(List.of(original));

        when(original.getPreviousQuantity()).thenReturn(10);
        when(original.getNewQuantity()).thenReturn(6);

        when(transactionRepository.existsByReversesTransactionId(originalId))
                .thenReturn(false);

        when(facilityRepository.findById(facilityId))
                .thenReturn(Optional.of(facility));

        when(facility.getStatus()).thenReturn("ACTIVE");

        when(medicineRepository.findById(medicineId))
                .thenReturn(Optional.of(medicine));

        when(medicine.getStatus()).thenReturn("ACTIVE");

        when(transactionRepository.saveAndFlush(
                any(MedicineStockTransaction.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        MedicineStockTransaction reversal =
                reversalService.reverseTransaction(
                        originalId,
                        userId,
                        "Incorrect consumption entry"
                );

        assertNotNull(reversal);

        assertEquals("STOCK_IN", reversal.getTransactionType());
        assertEquals(4, reversal.getQuantity());
        assertEquals(6, reversal.getPreviousQuantity());
        assertEquals(10, reversal.getNewQuantity());

        assertEquals(
                MedicineStockTransaction.PURPOSE_CONSUMPTION,
                reversal.getTransactionPurpose()
        );

        assertEquals(
                originalId,
                reversal.getReversesTransactionId()
        );

        assertNotNull(reversal.getTransactionDate());

        verify(inventory).adjustStockIn(4);
        verify(inventoryRepository).saveAndFlush(inventory);
    }
}
