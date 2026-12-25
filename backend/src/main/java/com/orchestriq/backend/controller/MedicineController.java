package com.orchestriq.backend.controller;

import com.orchestriq.backend.dto.CreateMedicineRequest;
import com.orchestriq.backend.dto.MedicineResponse;
import com.orchestriq.backend.dto.UpdateMedicineRequest;
import com.orchestriq.backend.dto.UpdateMedicineStatusRequest;
import com.orchestriq.backend.service.MedicineService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/medicines")
public class MedicineController {

    private final MedicineService medicineService;

    public MedicineController(MedicineService medicineService){
        this.medicineService = medicineService;
    }

    @PostMapping
    @PreAuthorize("hasRole('DISTRICT_ADMIN')")
    public ResponseEntity<MedicineResponse> createMedicine(
            @Valid
            @RequestBody CreateMedicineRequest request
    ){
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assert authentication != null;
        String userId = authentication.getName();

        UUID createdBy = UUID.fromString(userId);
        MedicineResponse medicineResponse = medicineService.createMedicine(request,createdBy);

        return ResponseEntity.status(HttpStatus.CREATED).body(medicineResponse);
    }

    @GetMapping
    public ResponseEntity<List<MedicineResponse>> getAllMedicines(){
        List<MedicineResponse> medicines = medicineService.getAllMedicines();
        return ResponseEntity.ok(medicines);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MedicineResponse> getMedicineById(
            @PathVariable UUID id
    ){
        MedicineResponse medicineResponse = medicineService.getMedicineById(id);
        return ResponseEntity.ok(medicineResponse);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('DISTRICT_ADMIN')")
    public ResponseEntity<MedicineResponse> updateMedicine(
            @PathVariable UUID id,
            @Valid
            @RequestBody UpdateMedicineRequest request
            ){
        MedicineResponse medicineResponse = medicineService.updateMedicine(id,request);
        return ResponseEntity.ok(medicineResponse);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('DISTRICT_ADMIN')")
    public ResponseEntity<MedicineResponse> updateMedicineStatus(
            @PathVariable UUID id,
            @Valid
            @RequestBody UpdateMedicineStatusRequest request
            ){
        MedicineResponse medicineResponse = medicineService.updateMedicineStatus(id,request);
        return ResponseEntity.ok(medicineResponse);
    }


    @GetMapping("/search/generic")
    public ResponseEntity<List<MedicineResponse>> searchByGenericName(
            @RequestParam String name) {

        return ResponseEntity.ok(
                medicineService.searchByGenericName(name)
        );
    }

    @GetMapping("/search/brand")
    public ResponseEntity<List<MedicineResponse>> searchByBrandName(
            @RequestParam String name) {

        return ResponseEntity.ok(
                medicineService.searchByBrandName(name)
        );
    }

    @GetMapping("/filter/category")
    public ResponseEntity<List<MedicineResponse>> filterByCategory(
            @RequestParam String category) {

        return ResponseEntity.ok(
                medicineService.filterByCategory(category)
        );
    }

    @GetMapping("/filter/status")
    public ResponseEntity<List<MedicineResponse>> filterByStatus(
            @RequestParam String status) {

        return ResponseEntity.ok(
                medicineService.filterByStatus(status)
        );
    }
}
