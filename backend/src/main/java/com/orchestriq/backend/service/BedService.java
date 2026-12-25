
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.CreateBedRequest;
import com.orchestriq.backend.dto.UpdateBedRequest;
import com.orchestriq.backend.dto.BedResponse;

import com.orchestriq.backend.entity.Bed;
import com.orchestriq.backend.entity.Designation;
import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.entity.Ward;

import com.orchestriq.backend.exception.ResourceConflictException;
import com.orchestriq.backend.exception.ResourceNotFoundException;

import com.orchestriq.backend.repository.BedRepository;
import com.orchestriq.backend.repository.DesignationRepository;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;
import com.orchestriq.backend.repository.WardRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.orchestriq.backend.repository.BedOccupancyRecordRepository;

@Service
@Transactional
public class BedService {

    private final BedRepository bedRepository;
    private final WardRepository wardRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DesignationRepository designationRepository;
    private final BedOccupancyRecordRepository occupancyRepository;

    private static final Set<String> BED_TYPES = Set.of(
            "GENERAL",
            "ICU",
            "EMERGENCY",
            "MATERNITY",
            "PEDIATRIC",
            "ISOLATION",
            "OBSERVATION"
    );

    private static final Set<String> BED_STATUSES = Set.of(
            "AVAILABLE",
            "MAINTENANCE",
            "BLOCKED"
    );

    private static final Set<String> STAFF_DESIGNATIONS = Set.of(
            "WARD ASSISTANT",
            "STAFF NURSE",
            "HEALTH WORKER",
            "MEDICAL OFFICER"
    );

    private static final Set<String> DOCTOR_DESIGNATIONS = Set.of(
            "SENIOR MEDICAL OFFICER",
            "CHIEF MEDICAL OFFICER",
            "CONSULTANT PHYSICIAN",
            "EMERGENCY MEDICAL OFFICER",
            "MEDICAL OFFICER"
    );

    public BedService(
            BedRepository bedRepository,
            WardRepository wardRepository,
            HealthcareFacilityRepository facilityRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            DesignationRepository designationRepository,
            BedOccupancyRecordRepository occupancyRepository
    ) {
        this.bedRepository = bedRepository;
        this.wardRepository = wardRepository;
        this.facilityRepository = facilityRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.designationRepository = designationRepository;
        this.occupancyRepository = occupancyRepository;
    }

    // 1. CREATE BED

    public BedResponse createBed(
            CreateBedRequest request,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        String designation = null;

        if ("HOSPITAL_STAFF".equals(role)) {
            designation = getUserDesignation(user);
        }

        validateCreatePermission(role, designation);

        Ward ward = wardRepository.findById(request.getWardId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Ward not found")
                );

        if (!"ACTIVE".equals(ward.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot create beds under an inactive ward"
            );
        }

        UUID facilityId = ward.getFacility().getFacilityId();

        validateFacilityAccess(facilityId, user, role);

        getActiveFacility(facilityId);

        String bedNumber = request.getBedNumber().trim();
        String bedType = normalizeBedType(request.getBedType());

        validateBedType(bedType);

        validateDuplicateBed(ward.getWardId(), bedNumber);

        Bed bed = Bed.create(
                ward,
                bedNumber,
                bedType,
                request.getDescription(),
                userId
        );

        Bed savedBed = bedRepository.save(bed);

        return mapToResponse(savedBed, false);
    }

    // 2. GET ALL BEDS

    @Transactional(readOnly = true)
    public List<BedResponse> getAllBeds(UUID userId) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        List<Bed> beds = getAccessibleBeds(user, role);

        return mapBedsToResponses(beds);
    }

    // 3. GET BED BY ID

    @Transactional(readOnly = true)
    public BedResponse getBedById(
            UUID bedId,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        Bed bed = bedRepository.findById(bedId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Bed not found")
                );

        validateFacilityAccess(
                bed.getWard().getFacility().getFacilityId(),
                user,
                role
        );

        boolean occupied =
                occupancyRepository.existsByBed_BedIdAndStatus(
                        bedId,
                        "ACTIVE"
                );

        return mapToResponse(bed, occupied);
    }

    // 4. UPDATE BED DETAILS

    public BedResponse updateBed(
            UUID bedId,
            UpdateBedRequest request,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        String designation = null;

        if ("HOSPITAL_STAFF".equals(role)) {
            designation = getUserDesignation(user);
        }

        validateEditPermission(role, designation);

        Bed bed = bedRepository.findById(bedId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Bed not found")
                );

        validateFacilityAccess(
                bed.getWard().getFacility().getFacilityId(),
                user,
                role
        );

        String bedNumber = request.getBedNumber().trim();
        String bedType = normalizeBedType(request.getBedType());

        validateBedType(bedType);

        validateDuplicateBedForUpdate(
                bed.getWard().getWardId(),
                bedNumber,
                bedId
        );

        bed.updateDetails(
                bedNumber,
                bedType,
                request.getDescription()
        );

        Bed updatedBed = bedRepository.save(bed);

        boolean occupied =
                occupancyRepository.existsByBed_BedIdAndStatus(
                        bedId,
                        "ACTIVE"
                );

        return mapToResponse(updatedBed, occupied);
    }

    // 5. UPDATE BED OPERATIONAL STATUS

    public BedResponse updateBedStatus(
            UUID bedId,
            String status,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        String designation = null;

        if ("HOSPITAL_STAFF".equals(role)) {
            designation = getUserDesignation(user);
        }

        validateStatusUpdatePermission(role, designation);

        Bed bed = bedRepository.findByBedIdForUpdate(bedId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Bed not found")
                );

        validateFacilityAccess(
                bed.getWard().getFacility().getFacilityId(),
                user,
                role
        );

        boolean occupied =
                occupancyRepository.existsByBed_BedIdAndStatus(
                        bedId,
                        "ACTIVE"
                );

        if (occupied) {
            throw new ResourceConflictException(
                    "Cannot change the operational status of an occupied bed. "
                            + "Release its occupancy first."
            );
        }

        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException(
                    "Bed status cannot be null"
            );
        }

        String normalizedStatus =
                status.trim().toUpperCase(Locale.ROOT);

        if (!BED_STATUSES.contains(normalizedStatus)) {
            throw new IllegalArgumentException(
                    "Invalid bed status. Allowed values: AVAILABLE, MAINTENANCE, BLOCKED. "
                            + "OCCUPIED is derived from active bed occupancy records."
            );
        }

        bed.changeStatus(normalizedStatus);

        return mapToResponse(bed, false);
    }

    // 6. SEARCH BEDS

    @Transactional(readOnly = true)
    public List<BedResponse> searchBeds(
            String bedNumber,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        if (bedNumber == null || bedNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Bed number is required for searching"
            );
        }

        List<Bed> beds = getAccessibleBeds(user, role);

        String searchTerm = bedNumber.trim().toLowerCase(Locale.ROOT);

        return mapBedsToResponses(
                beds.stream()
                        .filter(bed ->
                                bed.getBedNumber()
                                        .toLowerCase(Locale.ROOT)
                                        .contains(searchTerm)
                        )
                        .toList()
        );
    }

    // 7. FILTER BEDS BY STATUS

    @Transactional(readOnly = true)
    public List<BedResponse> filterBedsByStatus(
            String status,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException(
                    "Bed status is required"
            );
        }

        String normalizedStatus =
                status.trim().toUpperCase(Locale.ROOT);

        if (!BED_STATUSES.contains(normalizedStatus)
                && !normalizedStatus.equals("OCCUPIED")) {

            throw new IllegalArgumentException(
                    "Invalid bed status"
            );
        }

        List<Bed> beds = getAccessibleBeds(user, role);

        if (beds.isEmpty()) {
            return List.of();
        }

        List<UUID> bedIds = beds.stream()
                .map(Bed::getBedId)
                .toList();

        Set<UUID> occupiedBedIds = Set.copyOf(
                occupancyRepository.findActiveBedIds(bedIds)
        );

        return beds.stream()
                .filter(bed -> {

                    boolean occupied =
                            occupiedBedIds.contains(bed.getBedId());

                    if ("OCCUPIED".equals(normalizedStatus)) {
                        return occupied;
                    }

                    if ("AVAILABLE".equals(normalizedStatus)) {
                        return "AVAILABLE".equals(bed.getStatus())
                                && !occupied;
                    }

                    return normalizedStatus.equals(bed.getStatus())
                            && !occupied;
                })
                .map(bed -> mapToResponse(
                        bed,
                        occupiedBedIds.contains(bed.getBedId())
                ))
                .toList();
    }

    // 8. FILTER BEDS BY TYPE

    @Transactional(readOnly = true)
    public List<BedResponse> filterBedsByType(
            String bedType,
            UUID userId
    ) {

        User user = getActiveUser(userId);
        String role = getUserRole(user);

        String normalizedType = normalizeBedType(bedType);

        validateBedType(normalizedType);

        List<Bed> beds = getAccessibleBeds(user, role);

        List<Bed> filteredBeds = beds.stream()
                .filter(bed ->
                        normalizedType.equals(bed.getBedType())
                )
                .toList();

        return mapBedsToResponses(filteredBeds);
    }

    // 9. GET ACCESSIBLE BEDS

    private List<Bed> getAccessibleBeds(
            User user,
            String role
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return bedRepository.findAll();
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            UUID facilityId = user.getFacilityId();

            if (facilityId == null) {
                throw new IllegalArgumentException(
                        "User is not assigned to any facility"
                );
            }

            return bedRepository
                    .findAllByWard_Facility_FacilityId(facilityId);
        }

        if ("HOSPITAL_STAFF".equals(role)) {

            String designation = getUserDesignation(user);

            validateViewPermission(role, designation);

            UUID facilityId = user.getFacilityId();

            if (facilityId == null) {
                throw new IllegalArgumentException(
                        "User is not assigned to any facility"
                );
            }

            return bedRepository
                    .findAllByWard_Facility_FacilityId(facilityId);
        }

        if ("DOCTOR".equals(role)) {

            String designation = getUserDesignation(user);

            validateViewPermission(role, designation);

            List<UUID> facilityIds =
                    bedRepository.findActiveDoctorFacilityIds(
                            user.getUserId()
                    );

            List<Bed> beds = new ArrayList<>();

            for (UUID facilityId : facilityIds) {
                beds.addAll(
                        bedRepository
                                .findAllByWard_Facility_FacilityId(
                                        facilityId
                                )
                );
            }

            return beds;
        }

        throw new AccessDeniedException(
                "You are not authorized to view beds"
        );
    }

    // 10. VALIDATE FACILITY ACCESS

    private void validateFacilityAccess(
            UUID facilityId,
            User user,
            String role
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            if (user.getFacilityId() == null
                    || !facilityId.equals(user.getFacilityId())) {

                throw new AccessDeniedException(
                        "You are not authorized to access this facility"
                );
            }

            return;
        }

        if ("HOSPITAL_STAFF".equals(role)) {

            String designation = getUserDesignation(user);

            validateViewPermission(role, designation);

            if (user.getFacilityId() == null
                    || !facilityId.equals(user.getFacilityId())) {

                throw new AccessDeniedException(
                        "You are not authorized to access this facility"
                );
            }

            return;
        }

        if ("DOCTOR".equals(role)) {

            String designation = getUserDesignation(user);

            validateViewPermission(role, designation);

            List<UUID> facilityIds =
                    bedRepository.findActiveDoctorFacilityIds(
                            user.getUserId()
                    );

            if (!facilityIds.contains(facilityId)) {
                throw new AccessDeniedException(
                        "You are not assigned to this healthcare facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to access this facility"
        );
    }

    // 11. VALIDATE CREATE PERMISSION

    private void validateCreatePermission(
            String role,
            String designation
    ) {

        if ("DISTRICT_ADMIN".equals(role)
                || "HOSPITAL_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_STAFF".equals(role)
                && "WARD ASSISTANT".equals(designation)) {
            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to create beds"
        );
    }

    // 12. VALIDATE EDIT PERMISSION

    private void validateEditPermission(
            String role,
            String designation
    ) {

        if ("DISTRICT_ADMIN".equals(role)
                || "HOSPITAL_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_STAFF".equals(role)
                && "WARD ASSISTANT".equals(designation)) {
            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to update bed details"
        );
    }

    // 13. VALIDATE STATUS UPDATE PERMISSION

    private void validateStatusUpdatePermission(
            String role,
            String designation
    ) {

        if ("DISTRICT_ADMIN".equals(role)
                || "HOSPITAL_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_STAFF".equals(role)
                && "WARD ASSISTANT".equals(designation)) {
            return;
        }

        if ("HOSPITAL_STAFF".equals(role)
                && "STAFF NURSE".equals(designation)) {
            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to update bed status"
        );
    }

    // 14. VALIDATE VIEW PERMISSION

    private void validateViewPermission(
            String role,
            String designation
    ) {

        if ("HOSPITAL_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_STAFF".equals(role)
                && STAFF_DESIGNATIONS.contains(designation)) {
            return;
        }

        if ("DOCTOR".equals(role)
                && DOCTOR_DESIGNATIONS.contains(designation)) {
            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to view beds"
        );
    }

    // 15. VALIDATE ACTIVE USER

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

    // 16. GET USER ROLE

    private String getUserRole(User user) {

        Role role = roleRepository.findById(user.getRoleId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User role not found"
                        )
                );

        return role.getRoleName()
                .trim()
                .toUpperCase(Locale.ROOT);
    }

    // 17. GET USER DESIGNATION

    private String getUserDesignation(User user) {

        if (user.getDesignationId() == null) {
            throw new AccessDeniedException(
                    "User does not have an assigned designation"
            );
        }

        Designation designation =
                designationRepository.findById(
                        user.getDesignationId()
                ).orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User designation not found"
                        )
                );

        if (!"ACTIVE".equals(designation.getStatus())) {
            throw new AccessDeniedException(
                    "User designation is not active"
            );
        }

        return designation.getDesignationName()
                .trim()
                .toUpperCase(Locale.ROOT);
    }

    // 18. GET ACTIVE FACILITY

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
                    "Cannot create beds under an inactive facility"
            );
        }

        return facility;
    }

    // 19. VALIDATE BED TYPE

    private String normalizeBedType(String bedType) {

        if (bedType == null || bedType.isBlank()) {
            throw new IllegalArgumentException(
                    "Bed type cannot be null"
            );
        }

        return bedType.trim().toUpperCase(Locale.ROOT);
    }

    private void validateBedType(String bedType) {

        if (!BED_TYPES.contains(bedType)) {
            throw new IllegalArgumentException(
                    "Invalid bed type. Allowed values: "
                            + String.join(", ", BED_TYPES)
            );
        }
    }

    // 20. CHECK DUPLICATE BED

    private void validateDuplicateBed(
            UUID wardId,
            String bedNumber
    ) {

        if (bedRepository
                .existsByWard_WardIdAndBedNumberIgnoreCase(
                        wardId,
                        bedNumber
                )) {

            throw new ResourceConflictException(
                    "This bed number already exists in the selected ward"
            );
        }
    }

    // 21. CHECK DUPLICATE DURING UPDATE

    private void validateDuplicateBedForUpdate(
            UUID wardId,
            String bedNumber,
            UUID bedId
    ) {

        if (bedRepository
                .existsByWard_WardIdAndBedNumberIgnoreCaseAndBedIdNot(
                        wardId,
                        bedNumber,
                        bedId
                )) {

            throw new ResourceConflictException(
                    "Another bed with this number already exists in the ward"
            );
        }
    }

    // 22. ENTITY TO RESPONSE DTO


    private List<BedResponse> mapBedsToResponses(List<Bed> beds) {

        if (beds.isEmpty()) {
            return List.of();
        }

        List<UUID> bedIds = beds.stream()
                .map(Bed::getBedId)
                .toList();

        Set<UUID> occupiedBedIds = Set.copyOf(
                occupancyRepository.findActiveBedIds(bedIds)
        );

        return beds.stream()
                .map(bed -> mapToResponse(
                        bed,
                        occupiedBedIds.contains(bed.getBedId())
                ))
                .toList();
    }

    private BedResponse mapToResponse(
            Bed bed,
            boolean occupied
    ) {

        Ward ward = bed.getWard();

        return new BedResponse(
                bed.getBedId(),
                ward.getWardId(),
                ward.getWardName(),
                ward.getFacility().getFacilityId(),
                ward.getFacility().getFacilityName(),
                bed.getBedNumber(),
                bed.getBedType(),
                bed.getDescription(),
                bed.getStatus(),
                occupied ? "OCCUPIED" : "UNOCCUPIED",
                bed.getCreatedAt(),
                bed.getUpdatedAt()
        );
    }

}
