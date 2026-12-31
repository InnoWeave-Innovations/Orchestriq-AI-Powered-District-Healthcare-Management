package com.orchestriq.backend.dto.analytics;

import java.time.LocalDate;
import java.util.List;

public record MedicineStockMovementTrendResponse(
        LocalDate startDate,
        LocalDate endDate,
        String aggregation,
        List<StockMovementPeriod> data
) {

    public record StockMovementPeriod(
            LocalDate periodStart,
            long receiptInQuantity,
            long consumptionOutQuantity,
            long transferInQuantity,
            long transferOutQuantity,
            long adjustmentInQuantity,
            long adjustmentOutQuantity,
            long expiredWriteOffQuantity,
            long reversalInQuantity,
            long reversalOutQuantity
    ) {
    }
}