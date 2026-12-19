
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.MedicineStockSettingsRequest;
import com.orchestriq.backend.dto.MedicineStockSettingsResponse;
import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Medicine;
import com.orchestriq.backend.entity.MedicineStockSettings;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.MedicineRepository;
import com.orchestriq.backend.repository.MedicineStockSettingsRepository;
import com.orchestriq.backend.repository.UserRepository;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class MedicineStockSettingsService {

    private static final UUID DISTRICT_ADMIN_ROLE =
            UUID.fromString("5846fdce-e4ec-485f-a4a0-2f234f8cfcd6");

    private static final UUID HOSPITAL_ADMIN_ROLE =
            UUID.fromString("04eb8cbb-d05c-44cc-872f-79fd1823a26c");

    private final MedicineStockSettingsRepository settingsRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final MedicineRepository medicineRepository;
    private final UserRepository userRepository;

    public MedicineStockSettingsService(
            MedicineStockSettingsRepository settingsRepository,
            HealthcareFacilityRepository facilityRepository,
            MedicineRepository medicineRepository,
            UserRepository userRepository
    ) {
        this.settingsRepository = settingsRepository;
        this.facilityRepository = facilityRepository;
        this.medicineRepository = medicineRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public MedicineStockSettingsResponse saveSettings(
            MedicineStockSettingsRequest request,
            UUID authenticatedUserId
    ) {

        // 1. Validate authenticated user
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "Inactive users cannot manage stock settings"
            );
        }

        // 2. Determine facility based on user role
        UUID facilityId;

        if (DISTRICT_ADMIN_ROLE.equals(user.getRoleId())) {

            if (request.getFacilityId() == null) {
                throw new IllegalArgumentException(
                        "Facility ID is required for District Admin"
                );
            }

            facilityId = request.getFacilityId();

        } else if (HOSPITAL_ADMIN_ROLE.equals(user.getRoleId())) {

            if (user.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital Admin is not assigned to a facility"
                );
            }

            facilityId = user.getFacilityId();

        } else {
            throw new AccessDeniedException(
                    "You are not authorized to manage stock settings"
            );
        }

        // 3. Validate stock levels
        Integer minimum = request.getMinimumStockLevel();
        Integer reorder = request.getReorderLevel();
        Integer maximum = request.getMaximumStockLevel();

        if (minimum == null || reorder == null || maximum == null) {
            throw new IllegalArgumentException(
                    "All three stock levels are required"
            );
        }

        if (minimum < 0 || reorder < minimum || maximum < reorder) {
            throw new IllegalArgumentException(
                    "Stock levels must satisfy: minimum <= reorder <= maximum"
            );
        }

        // 4. Validate facility
        HealthcareFacility facility = facilityRepository.findById(facilityId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Healthcare facility not found"));

        if (!"ACTIVE".equalsIgnoreCase(facility.getStatus())) {
            throw new IllegalArgumentException(
                    "Stock settings cannot be configured for an inactive facility"
            );
        }

        // 5. Validate medicine
        Medicine medicine = medicineRepository.findById(request.getMedicineId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Medicine not found"));

        if (!"ACTIVE".equalsIgnoreCase(medicine.getStatus())) {
            throw new IllegalArgumentException(
                    "Stock settings cannot be configured for an inactive medicine"
            );
        }

        // 6. Find existing settings or create new settings
        MedicineStockSettings settings = settingsRepository
                .findByFacilityIdAndMedicineId(
                        facilityId,
                        request.getMedicineId()
                )
                .orElse(null);

        if (settings == null) {

            settings = MedicineStockSettings.create(
                    facilityId,
                    request.getMedicineId(),
                    minimum,
                    reorder,
                    maximum
            );

        } else {

            settings.updateStockLevels(
                    minimum,
                    reorder,
                    maximum
            );
        }

        // 7. Save and flush settings
        MedicineStockSettings savedSettings =
                settingsRepository.saveAndFlush(settings);

        // 8. Prepare response
        MedicineStockSettingsResponse response =
                new MedicineStockSettingsResponse();

        response.setSettingId(savedSettings.getSettingId());
        response.setFacilityId(savedSettings.getFacilityId());
        response.setMedicineId(savedSettings.getMedicineId());
        response.setMinimumStockLevel(savedSettings.getMinimumStockLevel());
        response.setReorderLevel(savedSettings.getReorderLevel());
        response.setMaximumStockLevel(savedSettings.getMaximumStockLevel());
        response.setCreatedAt(savedSettings.getCreatedAt());
        response.setUpdatedAt(savedSettings.getUpdatedAt());

        return response;
    }

    @Transactional(readOnly = true)
    public MedicineStockSettingsResponse getSettings(
            UUID facilityId,
            UUID medicineId,
            UUID authenticatedUserId
    ) {

        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "Inactive users cannot view stock settings"
            );
        }

        // Verify facility-level access
        if (HOSPITAL_ADMIN_ROLE.equals(user.getRoleId())) {

            if (user.getFacilityId() == null
                    || !user.getFacilityId().equals(facilityId)) {
                throw new AccessDeniedException(
                        "You cannot view another facility's stock settings"
                );
            }

        } else if (!DISTRICT_ADMIN_ROLE.equals(user.getRoleId())) {

            throw new AccessDeniedException(
                    "You are not authorized to view stock settings"
            );
        }

        MedicineStockSettings settings = settingsRepository
                .findByFacilityIdAndMedicineId(facilityId, medicineId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Stock settings not found"));

        return mapToResponse(settings);
    }

    private MedicineStockSettingsResponse mapToResponse(
            MedicineStockSettings settings
    ) {

        MedicineStockSettingsResponse response =
                new MedicineStockSettingsResponse();

        response.setSettingId(settings.getSettingId());
        response.setFacilityId(settings.getFacilityId());
        response.setMedicineId(settings.getMedicineId());
        response.setMinimumStockLevel(settings.getMinimumStockLevel());
        response.setReorderLevel(settings.getReorderLevel());
        response.setMaximumStockLevel(settings.getMaximumStockLevel());
        response.setCreatedAt(settings.getCreatedAt());
        response.setUpdatedAt(settings.getUpdatedAt());

        return response;
    }
}
