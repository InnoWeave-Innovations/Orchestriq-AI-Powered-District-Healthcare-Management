package com.orchestriq.backend.dto.analytics;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record MedicineTransferSummaryResponse(

        LocalDate startDate,
        LocalDate endDate,

        long totalTransferRequests,
        long pendingTransfers,
        long approvedTransfers,
        long rejectedTransfers,

        long dispatchedTransfers,
        long partiallyReceivedTransfers,
        long completedTransfers,

        long totalDispatchedQuantity,
        long totalReceivedQuantity,

        List<DonorActivity> donorActivity,
        List<RecipientActivity> recipientActivity

) {

    public record DonorActivity(
            UUID facilityId,
            String facilityName,
            long dispatchedTransferCount,
            long dispatchedQuantity
    ) {
    }

    public record RecipientActivity(
            UUID facilityId,
            String facilityName,
            long receivedTransferCount,
            long receivedQuantity
    ) {
    }
}