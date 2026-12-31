package com.orchestriq.backend.dto.analytics;

import java.time.LocalDate;
import java.util.List;

public record MedicineConsumptionTrendResponse(
        LocalDate startDate,
        LocalDate endDate,
        String aggregation,
        List<ConsumptionPeriod> data
) {
    public record ConsumptionPeriod(
            LocalDate periodStart,
            long quantityConsumed
    ) {
    }
}