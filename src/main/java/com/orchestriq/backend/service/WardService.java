
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.CreateWardRequest;
import com.orchestriq.backend.dto.UpdateWardRequest;
import com.orchestriq.backend.dto.WardResponse;

import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.entity.Ward;

import com.orchestriq.backend.exception.ResourceConflictException;
import com.orchestriq.backend.exception.ResourceNotFoundException;

import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;
import com.orchestriq.backend.repository.WardRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class WardService {

    private final WardRepository wardRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public WardService(
            WardRepository wardRepository,
            HealthcareFacilityRepository facilityRepository,
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.wardRepository = wardRepository;
        this.facilityRepository = facilityRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    // 1. CREATE WARD

    public WardResponse createWard(
            CreateWardRequest request,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        UUID facilityId;

        if ("DISTRICT_ADMIN".equals(role)) {

            facilityId = request.getFacilityId();

            if (facilityId == null) {
                throw new IllegalArgumentException(
                        "Facility ID is required for District Admin"
                );
            }

        } else if ("HOSPITAL_ADMIN".equals(role)) {

            facilityId = user.getFacilityId();

            if (facilityId == null) {
                throw new IllegalArgumentException(
                        "Hospital Admin is not assigned to any facility"
                );
            }

        } else {

            throw new AccessDeniedException(
                    "You are not authorized to create wards"
            );
        }

        HealthcareFacility facility =
                getActiveFacility(facilityId);

        String wardName = request.getWardName().trim();

        validateDuplicateWard(
                facilityId,
                wardName
        );

        Ward ward = Ward.create(
                facility,
                wardName,
                request.getDescription(),
                request.getFloorName(),
                userId
        );

        Ward savedWard = wardRepository.save(ward);

        return mapToResponse(savedWard);
    }

    // 2. GET ALL WARDS

    @Transactional(readOnly = true)
    public List<WardResponse> getAllWards(UUID userId) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        List<Ward> wards;

        if ("DISTRICT_ADMIN".equals(role)) {

            wards = wardRepository.findAll();

        } else if ("HOSPITAL_ADMIN".equals(role)) {

            UUID facilityId = user.getFacilityId();

            if (facilityId == null) {
                throw new IllegalArgumentException(
                        "Hospital Admin is not assigned to any facility"
                );
            }

            wards = wardRepository
                    .findAllByFacility_FacilityId(facilityId);

        } else {

            throw new AccessDeniedException(
                    "You are not authorized to view wards"
            );
        }

        return wards.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 3. GET WARD BY ID

    @Transactional(readOnly = true)
    public WardResponse getWardById(
            UUID wardId,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        Ward ward = wardRepository.findById(wardId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Ward not found"
                        )
                );

        validateWardAccess(ward, user, role);

        return mapToResponse(ward);
    }

    // 4. UPDATE WARD

    public WardResponse updateWard(
            UUID wardId,
            UpdateWardRequest request,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        Ward ward = wardRepository.findById(wardId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Ward not found"
                        )
                );

        validateWardAccess(ward, user, role);

        String wardName = request.getWardName().trim();

        validateDuplicateWardForUpdate(
                ward.getFacility().getFacilityId(),
                wardName,
                wardId
        );

        ward.updateDetails(
                wardName,
                request.getDescription(),
                request.getFloorName()
        );

        Ward updatedWard = wardRepository.save(ward);

        return mapToResponse(updatedWard);
    }

    // 5. ACTIVATE / DEACTIVATE WARD

    public WardResponse updateWardStatus(
            UUID wardId,
            String status,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        Ward ward = wardRepository.findById(wardId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Ward not found"
                        )
                );

        validateWardAccess(ward, user, role);

        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException(
                    "Ward status cannot be null"
            );
        }

        String normalizedStatus =
                status.trim().toUpperCase(Locale.ROOT);

        if (!normalizedStatus.equals("ACTIVE")
                && !normalizedStatus.equals("INACTIVE")) {

            throw new IllegalArgumentException(
                    "Invalid ward status. Allowed values: ACTIVE, INACTIVE"
            );
        }

        ward.changeStatus(normalizedStatus);

        Ward updatedWard = wardRepository.save(ward);

        return mapToResponse(updatedWard);
    }

    // 6. SEARCH WARDS

    @Transactional(readOnly = true)
    public List<WardResponse> searchWards(
            String wardName,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        if (wardName == null || wardName.isBlank()) {
            throw new IllegalArgumentException(
                    "Ward name is required for searching"
            );
        }

        List<Ward> wards;

        if ("DISTRICT_ADMIN".equals(role)) {

            wards = wardRepository
                    .findAllByWardNameContainingIgnoreCase(
                            wardName.trim()
                    );

        } else if ("HOSPITAL_ADMIN".equals(role)) {

            if (user.getFacilityId() == null) {
                throw new IllegalArgumentException(
                        "Hospital Admin is not assigned to any facility"
                );
            }

            wards = wardRepository
                    .findAllByFacility_FacilityIdAndWardNameContainingIgnoreCase(
                            user.getFacilityId(),
                            wardName.trim()
                    );

        } else {

            throw new AccessDeniedException(
                    "You are not authorized to search wards"
            );
        }

        return wards.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 7. FILTER WARDS BY STATUS

    @Transactional(readOnly = true)
    public List<WardResponse> filterWardsByStatus(
            String status,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException(
                    "Ward status is required"
            );
        }

        String normalizedStatus =
                status.trim().toUpperCase(Locale.ROOT);

        if (!normalizedStatus.equals("ACTIVE")
                && !normalizedStatus.equals("INACTIVE")) {

            throw new IllegalArgumentException(
                    "Invalid ward status. Allowed values: ACTIVE, INACTIVE"
            );
        }

        List<Ward> wards;

        if ("DISTRICT_ADMIN".equals(role)) {

            wards = wardRepository
                    .findAllByStatus(normalizedStatus);

        } else if ("HOSPITAL_ADMIN".equals(role)) {

            if (user.getFacilityId() == null) {
                throw new IllegalArgumentException(
                        "Hospital Admin is not assigned to any facility"
                );
            }

            wards = wardRepository
                    .findAllByFacility_FacilityIdAndStatus(
                            user.getFacilityId(),
                            normalizedStatus
                    );

        } else {

            throw new AccessDeniedException(
                    "You are not authorized to filter wards"
            );
        }

        return wards.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 8. VALIDATE ACTIVE USER

    private User getActiveUser(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"
                        )
                );

        if (!"ACTIVE".equals(user.getStatus())) {
            throw new AccessDeniedException(
                    "User account is not active"
            );
        }

        return user;
    }

    // 9. GET USER ROLE

    private String getUserRole(User user) {

        Role role = roleRepository.findById(user.getRoleId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User role not found"
                        )
                );

        return role.getRoleName();
    }

    // 10. GET ACTIVE FACILITY

    private HealthcareFacility getActiveFacility(
            UUID facilityId
    ) {

        HealthcareFacility facility =
                facilityRepository.findById(facilityId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Healthcare facility not found"
                                )
                        );

        if (!"ACTIVE".equals(facility.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot create wards under an inactive facility"
            );
        }

        return facility;
    }

    // 11. VALIDATE WARD ACCESS

    private void validateWardAccess(
            Ward ward,
            User user,
            String role
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            if (user.getFacilityId() == null
                    || !ward.getFacility().getFacilityId()
                    .equals(user.getFacilityId())) {

                throw new AccessDeniedException(
                        "You are not authorized to access this ward"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to access wards"
        );
    }

    // 12. CHECK DUPLICATE WARD

    private void validateDuplicateWard(
            UUID facilityId,
            String wardName
    ) {

        if (wardRepository
                .existsByFacility_FacilityIdAndWardNameIgnoreCase(
                        facilityId,
                        wardName
                )) {

            throw new ResourceConflictException(
                    "This ward already exists in the selected facility"
            );
        }
    }

    // 13. CHECK DUPLICATE DURING UPDATE

    private void validateDuplicateWardForUpdate(
            UUID facilityId,
            String wardName,
            UUID wardId
    ) {

        if (wardRepository
                .existsByFacility_FacilityIdAndWardNameIgnoreCaseAndWardIdNot(
                        facilityId,
                        wardName,
                        wardId
                )) {

            throw new ResourceConflictException(
                    "Another ward with this name already exists in the facility"
            );
        }
    }

    // 14. ENTITY TO RESPONSE DTO

    private WardResponse mapToResponse(Ward ward) {

        return new WardResponse(
                ward.getWardId(),
                ward.getFacility().getFacilityId(),
                ward.getFacility().getFacilityName(),
                ward.getWardName(),
                ward.getDescription(),
                ward.getFloorName(),
                ward.getStatus(),
                ward.getCreatedAt(),
                ward.getUpdatedAt()
        );
    }
}
