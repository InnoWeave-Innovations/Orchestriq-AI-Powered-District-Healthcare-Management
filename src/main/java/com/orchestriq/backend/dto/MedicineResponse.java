package com.orchestriq.backend.dto;

import java.util.UUID;

public class MedicineResponse {
    private UUID medicineId;
    private String medicineCode;
    private String genericName;
    private String brandName;
    private String strength;
    private String dosageForm;
    private String routeOfAdministration;
    private String category;
    private String manufacturer;
    private String description;
    private String status;
    public MedicineResponse(){}
    public MedicineResponse(
            UUID medicineId,
            String medicineCode,
            String genericName,
            String brandName,
            String strength,
            String dosageForm,
            String routeOfAdministration,
            String category,
            String manufacturer,
            String description,
            String status
    ){
        this.medicineId = medicineId;
        this.medicineCode = medicineCode;
        this.genericName = genericName;
        this.brandName = brandName;
        this.strength = strength;
        this.dosageForm = dosageForm;
        this.routeOfAdministration = routeOfAdministration;
        this.category = category;
        this.manufacturer = manufacturer;
        this.description = description;
        this.status = status;
    }
    public UUID getMedicineId(){
        return medicineId;
    }
    public String getMedicineCode(){
        return medicineCode;
    }
    public String getGenericName(){
        return genericName;
    }
    public String getBrandName(){
        return brandName;
    }
    public String getStrength(){
        return strength;
    }
    public String getDosageForm(){
        return dosageForm;
    }
    public String getRouteOfAdministration(){
        return routeOfAdministration;
    }
    public String getCategory(){
        return category;
    }
    public String getManufacturer(){
        return manufacturer;
    }
    public String getDescription(){
        return description;
    }
    public String getStatus(){
        return status;
    }
}
