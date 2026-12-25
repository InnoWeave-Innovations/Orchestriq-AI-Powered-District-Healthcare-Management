package com.orchestriq.backend.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "medicines", schema = "public")
public class Medicine {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name="medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name="medicine_code",nullable = false,unique = true,length=50)
    private String medicineCode;

    @Column(name="generic_name",nullable = false,length = 150)
    private String genericName;

    @Column(name="brand_name",length = 150)
    private String brandName;

    @Column(name="strength",length = 50)
    private String strength;

    @Column(name="dosage_form",length = 50)
    private String dosageForm;

    @Column(name="route_of_administration",length = 50)
    private String routeOfAdministration;

    @Column(name="category",length = 100)
    private String category;

    @Column(name="manufacturer", length = 150)
    private String manufacturer;

    @Column(name="description",columnDefinition = "TEXT")
    private String description;

    @Column(name="status",nullable = false,length = 10)
    private String status;

    @Column(name="created_by")
    private UUID createdBy;

    @Column(name="created_at",nullable = false)
    private OffsetDateTime createdAt;

    @Column(name="updated_at",nullable = false)
    private OffsetDateTime updatedAt;

    protected Medicine(){
    }

    public static Medicine create(
            String genericName,
            String brandName,
            String strength,
            String dosageForm,
            String routeOfAdministration,
            String category,
            String manufacturer,
            String description,
            UUID createdBy
    ){
        Medicine medicine = new Medicine();
        medicine.medicineCode = UUID.randomUUID().toString();
        medicine.genericName = genericName;
        medicine.brandName = brandName;
        medicine.strength = strength;
        medicine.dosageForm = dosageForm;
        medicine.routeOfAdministration = routeOfAdministration;
        medicine.category = category;
        medicine.manufacturer = manufacturer;
        medicine.description = description;
        medicine.status = "ACTIVE";
        medicine.createdBy = createdBy;

        return medicine;
    }

    @PrePersist
    protected void onCreate(){
        OffsetDateTime now = OffsetDateTime.now();
        if(medicineId == null){
            medicineId = UUID.randomUUID();
        }
        if(status == null){
            status = "ACTIVE";
        }
        if(createdAt == null){
            createdAt = now;
        }
        if(updatedAt == null){
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate(){
        updatedAt = OffsetDateTime.now();
    }

    public void updateDetails(
            String genericName,
            String brandName,
            String strength,
            String dosageForm,
            String routeOfAdministration,
            String category,
            String manufacturer,
            String description) {

        this.genericName = genericName;
        this.brandName = brandName;
        this.strength = strength;
        this.dosageForm = dosageForm;
        this.routeOfAdministration = routeOfAdministration;
        this.category = category;
        this.manufacturer = manufacturer;
        this.description = description;
    }

    public void changeStatus(String status) {
        this.status = status;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public String getMedicineCode() {
        return medicineCode;
    }

    public String getGenericName() {
        return genericName;
    }

    public String getBrandName() {
        return brandName;
    }

    public String getStrength() {
        return strength;
    }

    public String getDosageForm() {
        return dosageForm;
    }

    public String getRouteOfAdministration() {
        return routeOfAdministration;
    }

    public String getCategory() {
        return category;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public String getDescription() {
        return description;
    }

    public String getStatus() {
        return status;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
