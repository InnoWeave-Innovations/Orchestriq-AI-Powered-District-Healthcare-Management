package com.orchestriq.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateMedicineRequest {
        @NotBlank(message = "Medicine Name Cannot be null")
        @Size(
                max = 150,
                message = "Generic Name Cannot be Greater than 150"
        )
        private String genericName;
        @Size(
                max = 150,
                message = "Brand Name Cannot not Greater than 150"
        )
        private String brandName;
        @Size(
                max = 50,
                message = "Strength Cannot not Greater than 50"
        )
        private String strength;
        @Size(
                max = 50,
                message = "Dosage Form should not be Greater than 50"
        )
        private String dosageForm;
        @Size(
                max = 50,
                message = "Route of Administration should not be Greater than 50"
        )
        private String routeOfAdministration;
        @Size(
                max = 100,
                message = "Category should not be Greater than 100"
        )
        private String category;
        @Size(
                max = 150,
                message = "Manufacturer should not be Greater than 150"
        )
        private String manufacturer;
        @Size(
                max = 2000,
                message = "Description should not be Greater than 2000"
        )
        private String description;

        public CreateMedicineRequest(){}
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
}
