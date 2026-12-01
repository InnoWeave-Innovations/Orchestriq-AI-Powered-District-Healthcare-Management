package com.orchestriq.backend.repository;

import com.orchestriq.backend.entity.Medicine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MedicineRepository extends JpaRepository<Medicine, UUID> {
    List<Medicine> findByGenericNameContainingIgnoreCase(String genericName);
    List<Medicine> findByBrandNameContainingIgnoreCase(String brandName);
    List<Medicine> findByCategory(String category);
    List<Medicine> findByStatus(String status);
    boolean existsByGenericNameIgnoreCaseAndStrengthIgnoreCaseAndDosageFormIgnoreCaseAndRouteOfAdministrationIgnoreCase(
            String genericName,
            String strength,
            String dosageForm,
            String routeOfAdministration
    );
}
