
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.StockTransferResponse;

import com.orchestriq.backend.entity.MedicineInventory;
import com.orchestriq.backend.entity.MedicineStockTransfer;
import com.orchestriq.backend.entity.MedicineStockTransferBatch;
import com.orchestriq.backend.entity.MedicineStockTransferItem;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.repository.MedicineInventoryRepository;
import com.orchestriq.backend.repository.MedicineStockTransferBatchRepository;
import com.orchestriq.backend.repository.MedicineStockTransferItemRepository;
import com.orchestriq.backend.repository.MedicineStockTransferRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class MedicineStockTransferQueryService {

    private static final UUID DISTRICT_ADMIN_ROLE_ID =
            UUID.fromString("5846fdce-e4ec-485f-a4a0-2f234f8cfcd6");

    private static final UUID HOSPITAL_ADMIN_ROLE_ID =
            UUID.fromString("04eb8cbb-d05c-44cc-872f-79fd1823a26c");

    private static final UUID HOSPITAL_STAFF_ROLE_ID =
            UUID.fromString("224e0eda-ad7b-474d-9251-f6d91b73dc92");

    private final MedicineStockTransferRepository transferRepository;
    private final MedicineStockTransferItemRepository itemRepository;
    private final MedicineStockTransferBatchRepository batchRepository;
    private final MedicineInventoryRepository inventoryRepository;
    private final UserRepository userRepository;

    public MedicineStockTransferQueryService(
            MedicineStockTransferRepository transferRepository,
            MedicineStockTransferItemRepository itemRepository,
            MedicineStockTransferBatchRepository batchRepository,
            MedicineInventoryRepository inventoryRepository,
            UserRepository userRepository) {

        this.transferRepository = transferRepository;
        this.itemRepository = itemRepository;
        this.batchRepository = batchRepository;
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
    }

    // ==========================================
    // 1. GET TRANSFER DETAILS
    // ==========================================

    public StockTransferResponse getTransferDetails(
            UUID transferId,
            UUID authenticatedUserId) {

        User user = getActiveUser(authenticatedUserId);

        MedicineStockTransfer transfer =
                transferRepository.findById(transferId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Transfer request not found"
                        ));

        validateTransferAccess(user, transfer);

        List<MedicineStockTransferItem> items =
                itemRepository.findByTransferId(transferId);

        return buildDetailedResponse(transfer, items);
    }

    // ==========================================
    // 2. GET TRANSFER HISTORY
    // ==========================================

    public List<StockTransferResponse> getTransferHistory(
            UUID authenticatedUserId) {

        User user = getActiveUser(authenticatedUserId);

        List<MedicineStockTransfer> transfers;

        if (DISTRICT_ADMIN_ROLE_ID.equals(user.getRoleId())) {

            // District Admin can view all district transfers.

            transfers = transferRepository.findAll();

        } else if (HOSPITAL_ADMIN_ROLE_ID.equals(user.getRoleId())
                || HOSPITAL_STAFF_ROLE_ID.equals(user.getRoleId())) {

            // Facility users can view transfers involving
            // their assigned facility only.

            UUID facilityId = user.getFacilityId();

            if (facilityId == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User is not assigned to a facility"
                );
            }

            Map<UUID, MedicineStockTransfer> uniqueTransfers =
                    new LinkedHashMap<>();

            List<MedicineStockTransfer> outgoing =
                    transferRepository.findBySourceFacilityId(facilityId);

            List<MedicineStockTransfer> incoming =
                    transferRepository.findByDestinationFacilityId(facilityId);

            for (MedicineStockTransfer transfer : outgoing) {
                uniqueTransfers.put(
                        transfer.getTransferId(),
                        transfer
                );
            }

            for (MedicineStockTransfer transfer : incoming) {
                uniqueTransfers.put(
                        transfer.getTransferId(),
                        transfer
                );
            }

            transfers = new ArrayList<>(uniqueTransfers.values());

        } else {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view transfer history"
            );
        }

        // Latest transfer first.

        transfers.sort(
                Comparator.comparing(
                        MedicineStockTransfer::getRequestedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                )
        );

        List<StockTransferResponse> responses =
                new ArrayList<>();

        for (MedicineStockTransfer transfer : transfers) {

            List<MedicineStockTransferItem> items =
                    itemRepository.findByTransferId(
                            transfer.getTransferId()
                    );

            responses.add(
                    buildDetailedResponse(transfer, items)
            );
        }

        return responses;
    }

    // ==========================================
    // 3. USER VALIDATION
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
                    "Inactive users cannot view transfer information"
            );
        }

        return user;
    }

    // ==========================================
    // 4. TRANSFER ACCESS VALIDATION
    // ==========================================

    private void validateTransferAccess(
            User user,
            MedicineStockTransfer transfer) {

        // District Admin can view every transfer.

        if (DISTRICT_ADMIN_ROLE_ID.equals(user.getRoleId())) {
            return;
        }

        // Hospital Admin and Hospital Staff can view
        // transfers involving their assigned facility.

        if (HOSPITAL_ADMIN_ROLE_ID.equals(user.getRoleId())
                || HOSPITAL_STAFF_ROLE_ID.equals(user.getRoleId())) {

            UUID facilityId = user.getFacilityId();

            if (facilityId == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User is not assigned to a facility"
                );
            }

            boolean isSource =
                    facilityId.equals(transfer.getSourceFacilityId());

            boolean isDestination =
                    facilityId.equals(transfer.getDestinationFacilityId());

            if (isSource || isDestination) {
                return;
            }
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not authorized to view this transfer"
        );
    }

    // ==========================================
    // 5. DETAILED RESPONSE MAPPER
    // ==========================================

    private StockTransferResponse buildDetailedResponse(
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

        List<StockTransferResponse.TransferItemResponse>
                itemResponses = new ArrayList<>();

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

            // Retrieve batch records for this medicine item.

            List<MedicineStockTransferBatch> batches =
                    batchRepository.findByTransferItemId(
                            item.getTransferItemId()
                    );

            List<StockTransferResponse.TransferBatchResponse>
                    batchResponses = new ArrayList<>();

            for (MedicineStockTransferBatch batch : batches) {

                StockTransferResponse.TransferBatchResponse
                        batchResponse =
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

                // Retrieve original batch number.

                MedicineInventory sourceInventory =
                        inventoryRepository.findById(
                                batch.getSourceInventoryId()
                        ).orElse(null);

                if (sourceInventory != null) {
                    batchResponse.setBatchNumber(
                            sourceInventory.getBatchNumber()
                    );
                }

                batchResponses.add(batchResponse);
            }

            itemResponse.setBatches(batchResponses);

            itemResponses.add(itemResponse);
        }

        response.setItems(itemResponses);

        return response;
    }
}
