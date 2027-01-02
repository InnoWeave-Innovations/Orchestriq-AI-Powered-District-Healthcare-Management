
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.StockTransferRequest;
import com.orchestriq.backend.dto.StockTransferApprovalRequest;
import com.orchestriq.backend.dto.StockTransferDispatchRequest;
import com.orchestriq.backend.dto.StockTransferResponse;

import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Medicine;
import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineStockTransaction;
import com.orchestriq.backend.entity.MedicineStockTransfer;
import com.orchestriq.backend.entity.MedicineStockTransferBatch;
import com.orchestriq.backend.entity.MedicineStockTransferItem;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineRepository;
import com.orchestriq.backend.repository.MedicineStockTransactionRepository;
import com.orchestriq.backend.repository.MedicineStockTransferBatchRepository;
import com.orchestriq.backend.repository.MedicineStockTransferItemRepository;
import com.orchestriq.backend.repository.MedicineStockTransferRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.time.ZoneId;

@Service
public class MedicineStockTransferService {

    private static final UUID DISTRICT_ADMIN_ROLE_ID =
            UUID.fromString("5846fdce-e4ec-485f-a4a0-2f234f8cfcd6");

    private static final UUID HOSPITAL_ADMIN_ROLE_ID =
            UUID.fromString("04eb8cbb-d05c-44cc-872f-79fd1823a26c");

    private static final UUID HOSPITAL_STAFF_ROLE_ID =
            UUID.fromString("224e0eda-ad7b-474d-9251-f6d91b73dc92");

    private static final UUID PHARMACIST_DESIGNATION_ID =
            UUID.fromString("ee64b755-5c26-4354-b6ec-0e348b626107");

    private final MedicineStockTransferRepository transferRepository;
    private final MedicineStockTransferItemRepository itemRepository;
    private final MedicineStockTransferBatchRepository batchRepository;
    private final MedicineInventoryRepository inventoryRepository;
    private final MedicineStockTransactionRepository transactionRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final MedicineRepository medicineRepository;
    private final UserRepository userRepository;
    private final MedicineStockShortageMonitoringService shortageMonitoringService;

    public MedicineStockTransferService(
            MedicineStockTransferRepository transferRepository,
            MedicineStockTransferItemRepository itemRepository,
            MedicineStockTransferBatchRepository batchRepository,
            MedicineInventoryRepository inventoryRepository,
            MedicineStockTransactionRepository transactionRepository,
            HealthcareFacilityRepository facilityRepository,
            MedicineRepository medicineRepository,
            UserRepository userRepository
    ) {
        this(transferRepository, itemRepository, batchRepository, inventoryRepository,
                transactionRepository, facilityRepository, medicineRepository,
                userRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public MedicineStockTransferService(
            MedicineStockTransferRepository transferRepository,
            MedicineStockTransferItemRepository itemRepository,
            MedicineStockTransferBatchRepository batchRepository,
            MedicineInventoryRepository inventoryRepository,
            MedicineStockTransactionRepository transactionRepository,
            HealthcareFacilityRepository facilityRepository,
            MedicineRepository medicineRepository,
            UserRepository userRepository,
            MedicineStockShortageMonitoringService shortageMonitoringService
    ) {
        this.transferRepository = transferRepository;
        this.itemRepository = itemRepository;
        this.batchRepository = batchRepository;
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
        this.facilityRepository = facilityRepository;
        this.medicineRepository = medicineRepository;
        this.userRepository = userRepository;
        this.shortageMonitoringService = shortageMonitoringService;
    }

    // ==========================================
    // 1. CREATE TRANSFER REQUEST
    // ==========================================

    @Transactional
    public StockTransferResponse createTransferRequest(
            StockTransferRequest request,
            UUID authenticatedUserId) {

        User user = getActiveUser(authenticatedUserId);

        if (!HOSPITAL_ADMIN_ROLE_ID.equals(user.getRoleId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Hospital Admins can create transfer requests"
            );
        }

        UUID destinationFacilityId = user.getFacilityId();

        if (destinationFacilityId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Hospital Admin is not assigned to a facility"
            );
        }

        if (request.getSourceFacilityId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Source facility ID is required"
            );
        }

        UUID sourceFacilityId = request.getSourceFacilityId();

        if (sourceFacilityId.equals(destinationFacilityId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Source and destination facilities must be different"
            );
        }

        if (request.getDestinationFacilityId() != null
                && !destinationFacilityId.equals(
                request.getDestinationFacilityId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only request stock for your assigned facility"
            );
        }

        HealthcareFacility sourceFacility =
                facilityRepository.findById(sourceFacilityId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Source facility not found"
                        ));

        HealthcareFacility destinationFacility =
                facilityRepository.findById(destinationFacilityId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Destination facility not found"
                        ));

        if (!"ACTIVE".equalsIgnoreCase(sourceFacility.getStatus())
                || !"ACTIVE".equalsIgnoreCase(destinationFacility.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both facilities must be active"
            );
        }

        if (request.getReason() == null
                || request.getReason().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Transfer reason is required"
            );
        }

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "At least one medicine is required"
            );
        }

        Set<UUID> medicineIds = new HashSet<>();

        for (StockTransferRequest.TransferMedicineItem item
                : request.getItems()) {

            if (item == null
                    || item.getMedicineId() == null
                    || item.getRequestedQuantity() == null
                    || item.getRequestedQuantity() <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid medicine item or requested quantity"
                );
            }

            if (!medicineIds.add(item.getMedicineId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate medicine found in transfer request"
                );
            }
        }

        Map<UUID, Medicine> medicines =
                medicineRepository.findAllById(medicineIds)
                        .stream()
                        .collect(Collectors.toMap(
                                Medicine::getMedicineId,
                                Function.identity()
                        ));

        if (medicines.size() != medicineIds.size()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "One or more requested medicines were not found"
            );
        }

        for (Medicine medicine : medicines.values()) {
            if (!"ACTIVE".equalsIgnoreCase(medicine.getStatus())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Inactive medicines cannot be transferred"
                );
            }
        }

        String transferNumber =
                "TRF-" + UUID.randomUUID().toString().toUpperCase();

        MedicineStockTransfer transfer =
                MedicineStockTransfer.create(
                        transferNumber,
                        sourceFacilityId,
                        destinationFacilityId,
                        request.getReason().trim(),
                        authenticatedUserId
                );

        MedicineStockTransfer savedTransfer =
                transferRepository.saveAndFlush(transfer);

        List<MedicineStockTransferItem> transferItems =
                new ArrayList<>();

        for (StockTransferRequest.TransferMedicineItem item
                : request.getItems()) {

            transferItems.add(
                    MedicineStockTransferItem.create(
                            savedTransfer.getTransferId(),
                            item.getMedicineId(),
                            item.getRequestedQuantity()
                    )
            );
        }

        List<MedicineStockTransferItem> savedItems =
                itemRepository.saveAll(transferItems);

        return buildResponse(savedTransfer, savedItems);
    }

    // ==========================================
    // 2. APPROVE OR REJECT TRANSFER
    // ==========================================

    @Transactional
    public StockTransferResponse approveOrRejectTransfer(
            UUID transferId,
            StockTransferApprovalRequest request,
            UUID authenticatedUserId) {

        User user = getActiveUser(authenticatedUserId);

        if (!DISTRICT_ADMIN_ROLE_ID.equals(user.getRoleId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only District Admins can approve or reject transfers"
            );
        }

        MedicineStockTransfer transfer =
                transferRepository.findByTransferIdForUpdate(transferId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Transfer request not found"
                        ));

        if (!"REQUESTED".equals(transfer.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only requested transfers can be approved or rejected"
            );
        }

        if (request.getApproved() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Approval decision is required"
            );
        }

        List<MedicineStockTransferItem> transferItems =
                itemRepository.findByTransferId(transferId);

        if (transferItems.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Transfer contains no medicine items"
            );
        }

        if (!request.getApproved()) {

            transfer.setStatus("REJECTED");
            transfer.setApprovedBy(authenticatedUserId);
            transfer.setApprovedAt(OffsetDateTime.now());
            transfer.setApprovalRemarks(request.getRemarks());

            MedicineStockTransfer savedTransfer =
                    transferRepository.saveAndFlush(transfer);

            return buildResponse(savedTransfer, transferItems);
        }

        if (request.getItems() == null
                || request.getItems().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Approval quantities are required for every medicine"
            );
        }

        if (request.getItems().size() != transferItems.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Every transfer medicine must have exactly one approval quantity"
            );
        }

        Map<UUID, MedicineStockTransferItem> itemMap =
                transferItems.stream()
                        .collect(Collectors.toMap(
                                MedicineStockTransferItem::getTransferItemId,
                                Function.identity()
                        ));

        Set<UUID> processedItemIds = new HashSet<>();

        for (StockTransferApprovalRequest.ApprovedMedicineItem approvalItem
                : request.getItems()) {

            if (approvalItem == null
                    || approvalItem.getTransferItemId() == null
                    || approvalItem.getApprovedQuantity() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid approval item"
                );
            }

            UUID transferItemId = approvalItem.getTransferItemId();

            if (!processedItemIds.add(transferItemId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate transfer item in approval request"
                );
            }

            MedicineStockTransferItem transferItem =
                    itemMap.get(transferItemId);

            if (transferItem == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Approval contains an item that does not belong to this transfer"
                );
            }

            try {
                transferItem.approveQuantity(
                        approvalItem.getApprovedQuantity()
                );
            } catch (IllegalArgumentException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        exception.getMessage()
                );
            }
        }

        List<MedicineStockTransferItem> savedItems =
                itemRepository.saveAll(transferItems);

        transfer.setStatus("APPROVED");
        transfer.setApprovedBy(authenticatedUserId);
        transfer.setApprovedAt(OffsetDateTime.now());
        transfer.setApprovalRemarks(request.getRemarks());

        MedicineStockTransfer savedTransfer =
                transferRepository.saveAndFlush(transfer);

        return buildResponse(savedTransfer, savedItems);
    }

    // ==========================================
    // 3. DISPATCH STOCK
    // ==========================================

    @Transactional
    public StockTransferResponse dispatchTransfer(
            UUID transferId,
            StockTransferDispatchRequest request,
            UUID authenticatedUserId) {

        // Validate active user

        User user = getActiveUser(authenticatedUserId);

        // Only Pharmacists can dispatch

        if (!HOSPITAL_STAFF_ROLE_ID.equals(user.getRoleId())
                || !PHARMACIST_DESIGNATION_ID.equals(
                user.getDesignationId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Pharmacists can dispatch medicine stock"
            );
        }

        // Validate assigned facility

        UUID pharmacistFacilityId = user.getFacilityId();

        if (pharmacistFacilityId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Pharmacist is not assigned to a facility"
            );
        }

        // Lock transfer

        MedicineStockTransfer transfer =
                transferRepository.findByTransferIdForUpdate(transferId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Transfer request not found"
                        ));

        // Validate transfer status

        if (!"APPROVED".equals(transfer.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only approved transfers can be dispatched"
            );
        }

        // Pharmacist must belong to source facility

        if (!transfer.getSourceFacilityId().equals(
                pharmacistFacilityId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only dispatch stock from your assigned facility"
            );
        }

        // Validate dispatch request

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "At least one medicine must be dispatched"
            );
        }

        List<MedicineStockTransferItem> transferItems =
                itemRepository.findByTransferId(transferId);

        if (transferItems.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Transfer contains no medicine items"
            );
        }

        if (request.getItems().size() != transferItems.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "All approved medicines must be dispatched together"
            );
        }

        Map<UUID, MedicineStockTransferItem> itemMap =
                transferItems.stream()
                        .collect(Collectors.toMap(
                                MedicineStockTransferItem::getTransferItemId,
                                Function.identity()
                        ));

        Set<UUID> processedItemIds = new HashSet<>();

        if (shortageMonitoringService != null) {
            shortageMonitoringService.lockFacilityMedicines(
                    transfer.getSourceFacilityId(),
                    transferItems.stream()
                            .map(MedicineStockTransferItem::getMedicineId)
                            .collect(Collectors.toSet()));
        }

        LocalDate currentDate = LocalDate.now();

        List<MedicineInventory> updatedInventories =
                new ArrayList<>();

        List<MedicineStockTransaction> transactions =
                new ArrayList<>();

        List<MedicineStockTransferBatch> transferBatches =
                new ArrayList<>();

        // Process each approved medicine

        for (StockTransferDispatchRequest.DispatchItem dispatchItem
                : request.getItems()) {

            if (dispatchItem == null
                    || dispatchItem.getTransferItemId() == null
                    || dispatchItem.getDispatchedQuantity() == null
                    || dispatchItem.getDispatchedQuantity() <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid dispatch item or quantity"
                );
            }

            UUID transferItemId = dispatchItem.getTransferItemId();

            if (!processedItemIds.add(transferItemId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate medicine item in dispatch request"
                );
            }

            MedicineStockTransferItem transferItem =
                    itemMap.get(transferItemId);

            if (transferItem == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Dispatch item does not belong to this transfer"
                );
            }

            Integer approvedQuantity =
                    transferItem.getApprovedQuantity();

            if (approvedQuantity == null || approvedQuantity <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Transfer item has no valid approved quantity"
                );
            }

            if (!approvedQuantity.equals(
                    dispatchItem.getDispatchedQuantity())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Dispatch quantity must equal the approved quantity"
                );
            }

            // Fetch eligible batches in FEFO order with row locks

            List<MedicineInventory> availableBatches =
                    inventoryRepository.findAvailableBatchesForUpdate(
                            transfer.getSourceFacilityId(),
                            transferItem.getMedicineId(),
                            currentDate
                    );

            int totalAvailable = availableBatches.stream()
                    .mapToInt(MedicineInventory::getAvailableQuantity)
                    .sum();

            if (totalAvailable < approvedQuantity) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Insufficient non-expired stock for medicine: "
                                + transferItem.getMedicineId()
                );
            }

            // Deduct stock from earliest-expiry batches first

            int remainingQuantity = approvedQuantity;

            for (MedicineInventory inventory : availableBatches) {

                if (remainingQuantity == 0) {
                    break;
                }

                int previousQuantity =
                        inventory.getAvailableQuantity();

                int deduction = Math.min(
                        previousQuantity,
                        remainingQuantity
                );

                inventory.deductStock(deduction);

                int newQuantity =
                        inventory.getAvailableQuantity();

                updatedInventories.add(inventory);

                // Create source batch transfer record

                MedicineStockTransferBatch transferBatch =
                        MedicineStockTransferBatch.create(
                                transferItem.getTransferItemId(),
                                inventory.getInventoryId(),
                                deduction
                        );

                transferBatches.add(transferBatch);


// Create immutable stock transaction

                String transactionPurpose =
                        MedicineInventory.CLASSIFICATION_TEST.equals(
                                inventory.getInventoryClassification()
                        )
                                ? MedicineStockTransaction.PURPOSE_TEST
                                : MedicineStockTransaction.PURPOSE_TRANSFER;

                MedicineStockTransaction transaction =
                        MedicineStockTransaction.create(
                                inventory.getInventoryId(),
                                "STOCK_OUT",
                                deduction,
                                previousQuantity,
                                newQuantity,
                                null,
                                transfer.getTransferNumber(),
                                "Stock transfer dispatch. Transfer ID: "
                                        + transfer.getTransferId()
                                        + ". Batch: "
                                        + inventory.getBatchNumber(),
                                authenticatedUserId,
                                transactionPurpose,
                                OffsetDateTime.now(ZoneId.of("Asia/Kolkata")),
                                null
                        );

                transaction.setMovementOrigin(
                        MedicineStockTransaction.ORIGIN_TRANSFER
                );

                transactions.add(transaction);

                remainingQuantity -= deduction;
            }

            if (remainingQuantity != 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Unable to dispatch the full approved quantity"
                );
            }
        }

        // Save inventory changes

        inventoryRepository.saveAllAndFlush(updatedInventories);

        // Save batch allocation records

        batchRepository.saveAllAndFlush(transferBatches);

        // Save stock audit transactions

        transactionRepository.saveAllAndFlush(transactions);

        if (shortageMonitoringService != null) {
            transferItems.stream()
                    .map(MedicineStockTransferItem::getMedicineId)
                    .distinct()
                    .forEach(medicineId -> shortageMonitoringService.evaluate(
                            transfer.getSourceFacilityId(), medicineId));
        }

        // Update transfer status

        transfer.setStatus("DISPATCHED");
        transfer.setDispatchedBy(authenticatedUserId);
        transfer.setDispatchedAt(
                OffsetDateTime.now(ZoneId.of("Asia/Kolkata"))
        );
        transfer.setDispatchRemarks(request.getRemarks());

        MedicineStockTransfer savedTransfer =
                transferRepository.saveAndFlush(transfer);

        return buildResponse(savedTransfer, transferItems);
    }

    // ==========================================
    // 4. COMMON USER VALIDATION
    // ==========================================

    private User getActiveUser(UUID authenticatedUserId) {

        if (authenticatedUserId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user ID is required"
            );
        }

        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Inactive users cannot perform this operation"
            );
        }

        return user;
    }

    // ==========================================
    // 5. COMMON RESPONSE MAPPER
    // ==========================================


    private StockTransferResponse buildResponse(
            MedicineStockTransfer transfer,
            List<MedicineStockTransferItem> items) {

        StockTransferResponse response =
                new StockTransferResponse();

        response.setTransferId(transfer.getTransferId());
        response.setTransferNumber(transfer.getTransferNumber());

        response.setSourceFacilityId(transfer.getSourceFacilityId());
        response.setDestinationFacilityId(
                transfer.getDestinationFacilityId()
        );

        response.setStatus(transfer.getStatus());
        response.setReason(transfer.getReason());

        response.setRequestedBy(transfer.getRequestedBy());
        response.setApprovedBy(transfer.getApprovedBy());
        response.setDispatchedBy(transfer.getDispatchedBy());
        response.setReceivedBy(transfer.getReceivedBy());

        response.setApprovalRemarks(transfer.getApprovalRemarks());
        response.setDispatchRemarks(transfer.getDispatchRemarks());
        response.setReceiptRemarks(transfer.getReceiptRemarks());

        response.setRequestedAt(transfer.getRequestedAt());
        response.setApprovedAt(transfer.getApprovedAt());
        response.setDispatchedAt(transfer.getDispatchedAt());
        response.setReceivedAt(transfer.getReceivedAt());

        List<StockTransferResponse.TransferItemResponse> itemResponses =
                new ArrayList<>();

        for (MedicineStockTransferItem item : items) {

            StockTransferResponse.TransferItemResponse itemResponse =
                    new StockTransferResponse.TransferItemResponse();

            itemResponse.setTransferItemId(item.getTransferItemId());
            itemResponse.setMedicineId(item.getMedicineId());

            itemResponse.setRequestedQuantity(
                    item.getRequestedQuantity()
            );

            itemResponse.setApprovedQuantity(
                    item.getApprovedQuantity()
            );

            // Retrieve all batch allocations for this transfer item.

            List<MedicineStockTransferBatch> transferBatches =
                    batchRepository.findByTransferItemId(
                            item.getTransferItemId()
                    );

            List<StockTransferResponse.TransferBatchResponse> batchResponses =
                    new ArrayList<>();

            for (MedicineStockTransferBatch batch : transferBatches) {

                StockTransferResponse.TransferBatchResponse batchResponse =
                        new StockTransferResponse.TransferBatchResponse();

                batchResponse.setTransferBatchId(
                        batch.getTransferBatchId()
                );

                batchResponse.setSourceInventoryId(
                        batch.getSourceInventoryId()
                );

                batchResponse.setDestinationInventoryId(
                        batch.getDestinationInventoryId()
                );

                batchResponse.setDispatchedQuantity(
                        batch.getDispatchedQuantity()
                );

                batchResponse.setReceivedQuantity(
                        batch.getReceivedQuantity()
                );

                batchResponse.setCreatedAt(batch.getCreatedAt());
                batchResponse.setUpdatedAt(batch.getUpdatedAt());

                // Retrieve original source batch number.

                inventoryRepository.findById(batch.getSourceInventoryId())
                        .ifPresent(sourceInventory ->
                                batchResponse.setBatchNumber(
                                        sourceInventory.getBatchNumber()
                                )
                        );

                batchResponses.add(batchResponse);
            }

            // Return an empty array instead of null when no batches exist.

            itemResponse.setBatches(batchResponses);

            itemResponses.add(itemResponse);
        }

        response.setItems(itemResponses);

        return response;
    }

}
