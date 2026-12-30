
package com.orchestriq.backend.dto;

import com.orchestriq.backend.entity.Medicine;

import java.util.UUID;

public record MedicineAvailabilityResponse(
        UUID medicineId,
        String medicineCode,
        String genericName,
        String brandName,
        String strength,
        String dosageForm,
        String routeOfAdministration,
        Long availableQuantity,
        String availabilityStatus
) {
    public static MedicineAvailabilityResponse from(
            Medicine medicine,
            Long availableQuantity
    ) {
        long quantity = availableQuantity == null ? 0L : availableQuantity;

        return new MedicineAvailabilityResponse(
                medicine.getMedicineId(),
                medicine.getMedicineCode(),
                medicine.getGenericName(),
                medicine.getBrandName(),
                medicine.getStrength(),
                medicine.getDosageForm(),
                medicine.getRouteOfAdministration(),
                quantity,
                quantity > 0 ? "AVAILABLE" : "OUT_OF_STOCK"
        );
    }
}
