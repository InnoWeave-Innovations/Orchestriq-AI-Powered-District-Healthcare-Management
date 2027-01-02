
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.StockTransferReceiptRequest;
import com.orchestriq.backend.dto.StockTransferResponse;

import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineStockTransaction;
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

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.time.ZoneId;

@Service
public class MedicineStockTransferReceiptService {

    private static final UUID HOSPITAL_STAFF_ROLE_ID =
            UUID.fromString("224e0eda-ad7b-474d-9251-f6d91b73dc92");

    private static final UUID PHARMACIST_DESIGNATION_ID =
            UUID.fromString("ee64b755-5c26-4354-b6ec-0e348b626107");

    private final MedicineStockTransferRepository transferRepository;
    private final MedicineStockTransferItemRepository itemRepository;
    private final MedicineStockTransferBatchRepository batchRepository;
    private final MedicineInventoryRepository inventoryRepository;
    private final MedicineStockTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final MedicineStockShortageMonitoringService shortageMonitoringService;

    public MedicineStockTransferReceiptService(
            MedicineStockTransferRepository transferRepository,
            MedicineStockTransferItemRepository itemRepository,
            MedicineStockTransferBatchRepository batchRepository,
            MedicineInventoryRepository inventoryRepository,
            MedicineStockTransactionRepository transactionRepository,
            UserRepository userRepository
    ) {
        this(transferRepository, itemRepository, batchRepository, inventoryRepository,
                transactionRepository, userRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public MedicineStockTransferReceiptService(
            MedicineStockTransferRepository transferRepository,
            MedicineStockTransferItemRepository itemRepository,
            MedicineStockTransferBatchRepository batchRepository,
            MedicineInventoryRepository inventoryRepository,
            MedicineStockTransactionRepository transactionRepository,
            UserRepository userRepository,
            MedicineStockShortageMonitoringService shortageMonitoringService
    ) {
        this.transferRepository = transferRepository;
        this.itemRepository = itemRepository;
        this.batchRepository = batchRepository;
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.shortageMonitoringService = shortageMonitoringService;
    }

    // ==========================================
    // CONFIRM STOCK RECEIPT
    // ==========================================

    @Transactional
    public StockTransferResponse receiveTransfer(
            UUID transferId,
            StockTransferReceiptRequest request,
            UUID authenticatedUserId) {

        // 1. Validate authenticated user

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
                    "Inactive users cannot receive stock"
            );
        }

        // 2. Only active Pharmacists can confirm receipt

        if (!HOSPITAL_STAFF_ROLE_ID.equals(user.getRoleId())
                || !PHARMACIST_DESIGNATION_ID.equals(
                user.getDesignationId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Pharmacists can confirm stock receipt"
            );
        }

        UUID pharmacistFacilityId = user.getFacilityId();

        if (pharmacistFacilityId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Pharmacist is not assigned to a facility"
            );
        }

        // 3. Lock transfer record

        MedicineStockTransfer transfer =
                transferRepository.findByTransferIdForUpdate(transferId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Transfer request not found"
                        ));

        // 4. Validate transfer status

        if (!"DISPATCHED".equals(transfer.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only dispatched transfers can be received"
            );
        }

        // 5. Verify destination facility

        if (!transfer.getDestinationFacilityId().equals(
                pharmacistFacilityId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only receive stock for your assigned facility"
            );
        }

        // 6. Validate receipt request

        if (request == null
                || request.getBatches() == null
                || request.getBatches().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "At least one batch receipt is required"
            );
        }

        // 7. Retrieve transfer items and dispatched batches

        List<MedicineStockTransferItem> transferItems =
                itemRepository.findByTransferId(transferId);

        if (shortageMonitoringService != null) {
            shortageMonitoringService.lockFacilityMedicines(
                    transfer.getDestinationFacilityId(),
                    transferItems.stream()
                            .map(MedicineStockTransferItem::getMedicineId)
                            .collect(java.util.stream.Collectors.toSet()));
        }

        Map<UUID, MedicineStockTransferItem> itemMap =
                new HashMap<>();

        List<MedicineStockTransferBatch> transferBatches =
                new ArrayList<>();

        for (MedicineStockTransferItem item : transferItems) {

            itemMap.put(item.getTransferItemId(), item);

            List<MedicineStockTransferBatch> batches =
                    batchRepository.findByTransferItemId(
                            item.getTransferItemId()
                    );

            transferBatches.addAll(batches);
        }

        if (transferBatches.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No dispatched batches found for this transfer"
            );
        }

        // 8. Every dispatched batch must be accounted for

        if (request.getBatches().size() != transferBatches.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Receipt must include every dispatched batch exactly once"
            );
        }

        Map<UUID, MedicineStockTransferBatch> batchMap =
                new HashMap<>();

        for (MedicineStockTransferBatch batch : transferBatches) {

            // Protect against previously confirmed batch records.

            if (batch.getDestinationInventoryId() != null
                    || batch.getReceivedQuantity() != 0) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A transfer batch has already been received"
                );
            }

            batchMap.put(
                    batch.getTransferBatchId(),
                    batch
            );
        }

        Set<UUID> processedBatchIds = new HashSet<>();

        // Tracks whether at least one batch was partially received.

        boolean hasPartialReceipt = false;

        List<MedicineInventory> updatedInventories =
                new ArrayList<>();

        List<MedicineStockTransaction> transactions =
                new ArrayList<>();

        LocalDate currentDate = LocalDate.now();

        // 9. Process each received batch

        for (StockTransferReceiptRequest.ReceivedBatchItem receiptItem
                : request.getBatches()) {

            if (receiptItem == null
                    || receiptItem.getTransferBatchId() == null
                    || receiptItem.getReceivedQuantity() == null
                    || receiptItem.getReceivedQuantity() < 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid batch receipt details"
                );
            }

            UUID transferBatchId =
                    receiptItem.getTransferBatchId();

            if (!processedBatchIds.add(transferBatchId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate transfer batch in receipt request"
                );
            }

            MedicineStockTransferBatch transferBatch =
                    batchMap.get(transferBatchId);

            if (transferBatch == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Batch does not belong to this transfer"
                );
            }

            Integer dispatchedQuantity =
                    transferBatch.getDispatchedQuantity();

            Integer receivedQuantity =
                    receiptItem.getReceivedQuantity();

            if (receivedQuantity > dispatchedQuantity) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Received quantity cannot exceed dispatched quantity"
                );
            }

            // Identify partial or zero receipt.

            if (receivedQuantity < dispatchedQuantity) {
                hasPartialReceipt = true;
            }

            MedicineStockTransferItem transferItem =
                    itemMap.get(transferBatch.getTransferItemId());

            if (transferItem == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Transfer item not found for dispatched batch"
                );
            }

            // 10. Retrieve original source inventory batch

            MedicineInventory sourceInventory =
                    inventoryRepository.findById(
                            transferBatch.getSourceInventoryId()
                    ).orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Original source inventory batch not found"
                    ));

            if (!sourceInventory.getFacilityId().equals(
                    transfer.getSourceFacilityId())
                    || !sourceInventory.getMedicineId().equals(
                    transferItem.getMedicineId())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Source inventory does not match transfer details"
                );
            }

            // 11. Handle zero receipt correctly

            if (receivedQuantity == 0) {

                // No destination inventory is created.
                // Record the batch as received with zero quantity.

                transferBatch.confirmReceipt(
                        null,
                        0
                );

                continue;
            }

            // 12. Prevent expired medicines entering available stock

            if (sourceInventory.getExpiryDate().isBefore(currentDate)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Expired batches cannot be added to destination stock"
                );
            }

            // 13. Find existing destination batch with row lock

            MedicineInventory destinationInventory =
                    inventoryRepository.findBatchForUpdate(
                            transfer.getDestinationFacilityId(),
                            transferItem.getMedicineId(),
                            sourceInventory.getBatchNumber()
                    ).orElse(null);

            int previousQuantity;
            int newQuantity;

            if (destinationInventory == null) {

                // Create new destination inventory batch

                destinationInventory = MedicineInventory.create(
                        transfer.getDestinationFacilityId(),
                        transferItem.getMedicineId(),
                        sourceInventory.getBatchNumber(),
                        sourceInventory.getManufacturingDate(),
                        sourceInventory.getExpiryDate(),
                        receivedQuantity,
                        sourceInventory.getInventoryClassification(),
                        authenticatedUserId
                );

                previousQuantity = 0;
                newQuantity = receivedQuantity;

                // Save immediately to generate inventory UUID.

                destinationInventory =
                        inventoryRepository.saveAndFlush(
                                destinationInventory
                        );

            } else {

                // Verify original batch dates match

                if (!destinationInventory.getManufacturingDate()
                        .equals(sourceInventory.getManufacturingDate())
                        || !destinationInventory.getExpiryDate()
                        .equals(sourceInventory.getExpiryDate())) {

                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Existing destination batch dates do not match source batch"
                    );
                }

                // Classification must also match.
                // Never merge TEST stock into OPERATIONAL stock or vice versa.

                if (!destinationInventory.getInventoryClassification()
                        .equals(sourceInventory.getInventoryClassification())) {

                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Source and destination inventory classifications do not match"
                    );
                }

                previousQuantity =
                        destinationInventory.getAvailableQuantity();

                try {
                    destinationInventory.receiveStock(receivedQuantity);

                } catch (ArithmeticException exception) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Destination stock quantity exceeds supported limit"
                    );
                }

                newQuantity =
                        destinationInventory.getAvailableQuantity();

                updatedInventories.add(destinationInventory);
            }

            // 14. Update transfer batch receipt details

            transferBatch.confirmReceipt(
                    destinationInventory.getInventoryId(),
                    receivedQuantity
            );

            // 15. Create STOCK_IN transaction

            String transactionPurpose =
                    MedicineInventory.CLASSIFICATION_TEST.equals(
                            sourceInventory.getInventoryClassification()
                    )
                            ? MedicineStockTransaction.PURPOSE_TEST
                            : MedicineStockTransaction.PURPOSE_TRANSFER;

            MedicineStockTransaction transaction =
                    MedicineStockTransaction.create(
                            destinationInventory.getInventoryId(),
                            "STOCK_IN",
                            receivedQuantity,
                            previousQuantity,
                            newQuantity,
                            null,
                            transfer.getTransferNumber(),
                            "Stock transfer receipt. Transfer ID: "
                                    + transfer.getTransferId()
                                    + ". Source batch: "
                                    + sourceInventory.getBatchNumber(),
                            authenticatedUserId,
                            transactionPurpose,
                            OffsetDateTime.now(ZoneId.of("Asia/Kolkata")),
                            null
                    );

            transaction.setMovementOrigin(
                    MedicineStockTransaction.ORIGIN_TRANSFER
            );

            transactions.add(transaction);
        }

        // 16. Save existing destination inventory updates

        inventoryRepository.saveAllAndFlush(updatedInventories);

        // 17. Save receipt batch records

        batchRepository.saveAllAndFlush(transferBatches);

        // 18. Save stock transactions

        transactionRepository.saveAllAndFlush(transactions);

        if (shortageMonitoringService != null) {
            transferItems.stream()
                    .map(MedicineStockTransferItem::getMedicineId)
                    .distinct()
                    .forEach(medicineId -> shortageMonitoringService.evaluate(
                            transfer.getDestinationFacilityId(), medicineId));
        }

        // 19. Update transfer status based on actual received quantities

        transfer.setStatus(
                hasPartialReceipt
                        ? "PARTIALLY_RECEIVED"
                        : "RECEIVED"
        );

        transfer.setReceivedBy(authenticatedUserId);
        transfer.setReceivedAt(
                OffsetDateTime.now(ZoneId.of("Asia/Kolkata"))
        );
        transfer.setReceiptRemarks(request.getRemarks());

        MedicineStockTransfer savedTransfer =
                transferRepository.saveAndFlush(transfer);

        // 20. Build response

        return buildResponse(savedTransfer, transferItems);
    }

    // ==========================================
    // RESPONSE MAPPER
    // ==========================================

    private StockTransferResponse buildResponse(
            MedicineStockTransfer transfer,
            List<MedicineStockTransferItem> items) {

        StockTransferResponse response =
                new StockTransferResponse();

        response.setTransferId(transfer.getTransferId());
        response.setTransferNumber(transfer.getTransferNumber());

        response.setSourceFacilityId(
                transfer.getSourceFacilityId()
        );

        response.setDestinationFacilityId(
                transfer.getDestinationFacilityId()
        );

        response.setStatus(transfer.getStatus());
        response.setReason(transfer.getReason());

        response.setRequestedBy(transfer.getRequestedBy());
        response.setApprovedBy(transfer.getApprovedBy());
        response.setDispatchedBy(transfer.getDispatchedBy());
        response.setReceivedBy(transfer.getReceivedBy());

        response.setApprovalRemarks(
                transfer.getApprovalRemarks()
        );

        response.setDispatchRemarks(
                transfer.getDispatchRemarks()
        );

        response.setReceiptRemarks(
                transfer.getReceiptRemarks()
        );

        response.setRequestedAt(transfer.getRequestedAt());
        response.setApprovedAt(transfer.getApprovedAt());
        response.setDispatchedAt(transfer.getDispatchedAt());
        response.setReceivedAt(transfer.getReceivedAt());

        List<StockTransferResponse.TransferItemResponse> itemResponses =
                new ArrayList<>();

        for (MedicineStockTransferItem item : items) {

            StockTransferResponse.TransferItemResponse itemResponse =
                    new StockTransferResponse.TransferItemResponse();

            itemResponse.setTransferItemId(
                    item.getTransferItemId()
            );

            itemResponse.setMedicineId(
                    item.getMedicineId()
            );

            itemResponse.setRequestedQuantity(
                    item.getRequestedQuantity()
            );

            itemResponse.setApprovedQuantity(
                    item.getApprovedQuantity()
            );

            // Retrieve all dispatched batches for this transfer item.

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

                batchResponse.setCreatedAt(
                        batch.getCreatedAt()
                );

                batchResponse.setUpdatedAt(
                        batch.getUpdatedAt()
                );

                // Retrieve the original source batch number.

                inventoryRepository.findById(
                        batch.getSourceInventoryId()
                ).ifPresent(sourceInventory ->
                        batchResponse.setBatchNumber(
                                sourceInventory.getBatchNumber()
                        )
                );

                batchResponses.add(batchResponse);
            }

            // Always return a list, even when no batches exist.

            itemResponse.setBatches(batchResponses);

            itemResponses.add(itemResponse);
        }

        response.setItems(itemResponses);

        return response;
    }
}
