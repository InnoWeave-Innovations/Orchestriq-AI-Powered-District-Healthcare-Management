
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.DoctorSpecializationRequest;
import com.orchestriq.backend.dto.DoctorSpecializationResponse;

import com.orchestriq.backend.entity.Doctor;
import com.orchestriq.backend.entity.DoctorHospitalAssignment;
import com.orchestriq.backend.entity.DoctorSpecialization;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.Specialization;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.exception.DuplicateResourceException;
import com.orchestriq.backend.exception.ResourceNotFoundException;

import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;
import com.orchestriq.backend.repository.DoctorRepository;
import com.orchestriq.backend.repository.DoctorSpecializationRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.SpecializationRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.hibernate.exception.ConstraintViolationException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class DoctorSpecializationService {

    private static final String UNIQUE_MAPPING_CONSTRAINT =
            "doctor_specializations_unique";

    private final DoctorSpecializationRepository mappingRepository;
    private final DoctorRepository doctorRepository;
    private final SpecializationRepository specializationRepository;
    private final DoctorHospitalAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public DoctorSpecializationService(
            DoctorSpecializationRepository mappingRepository,
            DoctorRepository doctorRepository,
            SpecializationRepository specializationRepository,
            DoctorHospitalAssignmentRepository assignmentRepository,
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.mappingRepository = mappingRepository;
        this.doctorRepository = doctorRepository;
        this.specializationRepository = specializationRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    // --------------------------------------------------
    // 1. CREATE OR REACTIVATE MAPPING
    // --------------------------------------------------

    public DoctorSpecializationResponse assignSpecialization(
            DoctorSpecializationRequest request
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        validateManagementPermission(requester, role);

        Doctor doctor = doctorRepository.findById(request.doctorId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found")
                );

        if (!"ACTIVE".equalsIgnoreCase(doctor.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot assign specialization to an inactive doctor"
            );
        }

        Specialization specialization =
                specializationRepository.findById(
                        request.specializationId()
                ).orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Specialization not found"
                        )
                );

        if (!"ACTIVE".equalsIgnoreCase(specialization.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot assign an inactive specialization"
            );
        }

        if ("HOSPITAL_ADMIN".equals(role)) {
            validateDoctorFacilityAssignment(
                    doctor.getDoctorId(),
                    requester.getFacilityId()
            );
        }

        var existing = mappingRepository
                .findByDoctorIdAndSpecializationId(
                        doctor.getDoctorId(),
                        specialization.getSpecializationId()
                );

        if (existing.isPresent()) {

            DoctorSpecialization mapping = existing.get();

            if ("ACTIVE".equalsIgnoreCase(mapping.getStatus())) {
                throw new DuplicateResourceException(
                        "Doctor is already assigned this specialization"
                );
            }

            mapping.reactivate(requester.getUserId());

            return DoctorSpecializationResponse.from(
                    mappingRepository.saveAndFlush(mapping)
            );
        }

        DoctorSpecialization mapping = DoctorSpecialization.create(
                doctor.getDoctorId(),
                specialization.getSpecializationId(),
                requester.getUserId()
        );

        try {
            return DoctorSpecializationResponse.from(
                    mappingRepository.saveAndFlush(mapping)
            );

        } catch (DataIntegrityViolationException exception) {

            if (isDoctorSpecializationUniqueViolation(exception)) {
                throw new DuplicateResourceException(
                        "Doctor is already assigned this specialization"
                );
            }

            throw exception;
        }
    }

    // --------------------------------------------------
    // 2. GET MAPPINGS BY DOCTOR
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DoctorSpecializationResponse> getDoctorMappings(
            UUID doctorId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor not found");
        }

        validateDoctorReadAccess(requester, role, doctorId);

        return mappingRepository.findAllByDoctorId(doctorId)
                .stream()
                .map(DoctorSpecializationResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 3. GET MAPPINGS BY SPECIALIZATION
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DoctorSpecializationResponse> getSpecializationMappings(
            UUID specializationId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        if (!specializationRepository.existsById(specializationId)) {
            throw new ResourceNotFoundException(
                    "Specialization not found"
            );
        }

        List<DoctorSpecialization> mappings =
                mappingRepository.findAllBySpecializationId(
                        specializationId
                );

        if ("DISTRICT_ADMIN".equals(role)) {
            return toResponses(mappings);
        }

        if ("DOCTOR".equals(role)) {

            Doctor doctor = doctorRepository.findByUserId(
                            requester.getUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Doctor profile not found"
                            )
                    );

            return mappings.stream()
                    .filter(mapping ->
                            mapping.getDoctorId().equals(
                                    doctor.getDoctorId()
                            )
                    )
                    .map(DoctorSpecializationResponse::from)
                    .toList();
        }

        if ("HOSPITAL_ADMIN".equals(role)
                || "HOSPITAL_STAFF".equals(role)) {

            validateHospitalFacility(requester);

            Set<UUID> activeDoctorIds =
                    getActiveDoctorIdsForFacility(
                            requester.getFacilityId()
                    );

            return mappings.stream()
                    .filter(mapping ->
                            activeDoctorIds.contains(
                                    mapping.getDoctorId()
                            )
                    )
                    .map(DoctorSpecializationResponse::from)
                    .toList();
        }

        throw new AccessDeniedException(
                "You are not allowed to view specialization mappings"
        );
    }

    // --------------------------------------------------
    // 4. GET MAPPING BY ID
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public DoctorSpecializationResponse getMappingById(
            UUID mappingId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        DoctorSpecialization mapping = mappingRepository
                .findById(mappingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Doctor specialization mapping not found"
                        )
                );

        validateDoctorReadAccess(
                requester,
                role,
                mapping.getDoctorId()
        );

        return DoctorSpecializationResponse.from(mapping);
    }

    // --------------------------------------------------
    // 5. DEACTIVATE MAPPING
    // --------------------------------------------------

    public DoctorSpecializationResponse deactivateMapping(
            UUID mappingId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        validateManagementPermission(requester, role);

        DoctorSpecialization mapping = getMapping(mappingId);

        validateMappingManagementAccess(
                requester,
                role,
                mapping.getDoctorId()
        );

        if ("INACTIVE".equalsIgnoreCase(mapping.getStatus())) {
            throw new IllegalArgumentException(
                    "Doctor specialization mapping is already inactive"
            );
        }

        mapping.deactivate();

        return DoctorSpecializationResponse.from(
                mappingRepository.saveAndFlush(mapping)
        );
    }

    // --------------------------------------------------
    // 6. REACTIVATE MAPPING
    // --------------------------------------------------

    public DoctorSpecializationResponse reactivateMapping(
            UUID mappingId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        validateManagementPermission(requester, role);

        DoctorSpecialization mapping = getMapping(mappingId);

        validateMappingManagementAccess(
                requester,
                role,
                mapping.getDoctorId()
        );

        if ("ACTIVE".equalsIgnoreCase(mapping.getStatus())) {
            throw new DuplicateResourceException(
                    "Doctor specialization mapping is already active"
            );
        }

        Doctor doctor = doctorRepository.findById(
                        mapping.getDoctorId()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found")
                );

        if (!"ACTIVE".equalsIgnoreCase(doctor.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot reactivate mapping for an inactive doctor"
            );
        }

        Specialization specialization =
                specializationRepository.findById(
                        mapping.getSpecializationId()
                ).orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Specialization not found"
                        )
                );

        if (!"ACTIVE".equalsIgnoreCase(specialization.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot reactivate an inactive specialization mapping"
            );
        }

        mapping.reactivate(requester.getUserId());

        return DoctorSpecializationResponse.from(
                mappingRepository.saveAndFlush(mapping)
        );
    }

    // --------------------------------------------------
    // COMMON METHODS
    // --------------------------------------------------

    private DoctorSpecialization getMapping(UUID mappingId) {

        return mappingRepository.findById(mappingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Doctor specialization mapping not found"
                        )
                );
    }

    private List<DoctorSpecializationResponse> toResponses(
            List<DoctorSpecialization> mappings
    ) {
        return mappings.stream()
                .map(DoctorSpecializationResponse::from)
                .toList();
    }

    private Set<UUID> getActiveDoctorIdsForFacility(
            UUID facilityId
    ) {

        return assignmentRepository
                .findAllByFacilityIdAndStatus(facilityId, "ACTIVE")
                .stream()
                .filter(assignment ->
                        assignment.getUnassignedAt() == null
                )
                .map(DoctorHospitalAssignment::getDoctorId)
                .collect(Collectors.toSet());
    }

    private boolean isDoctorSpecializationUniqueViolation(
            DataIntegrityViolationException exception
    ) {

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof ConstraintViolationException violation) {

                return UNIQUE_MAPPING_CONSTRAINT.equals(
                        violation.getConstraintName()
                );
            }

            cause = cause.getCause();
        }

        return false;
    }

    private void validateManagementPermission(
            User requester,
            String role
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {
            validateHospitalFacility(requester);
            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to manage doctor specialization mappings"
        );
    }

    private void validateDoctorReadAccess(
            User requester,
            String role,
            UUID doctorId
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)
                || "HOSPITAL_STAFF".equals(role)) {

            validateHospitalFacility(requester);

            if (!hasActiveFacilityAssignment(
                    doctorId,
                    requester.getFacilityId()
            )) {
                throw new AccessDeniedException(
                        "Doctor is not assigned to your healthcare facility"
                );
            }

            return;
        }

        if ("DOCTOR".equals(role)) {

            Doctor doctor = doctorRepository.findByUserId(
                            requester.getUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Doctor profile not found"
                            )
                    );

            if (!doctor.getDoctorId().equals(doctorId)) {
                throw new AccessDeniedException(
                        "Doctors can only view their own specialization mappings"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to view doctor specialization mappings"
        );
    }

    private void validateMappingManagementAccess(
            User requester,
            String role,
            UUID doctorId
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            if (!hasActiveFacilityAssignment(
                    doctorId,
                    requester.getFacilityId()
            )) {
                throw new AccessDeniedException(
                        "Doctor is not assigned to your healthcare facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to manage doctor specialization mappings"
        );
    }

    private void validateHospitalFacility(User requester) {

        if (requester.getFacilityId() == null) {
            throw new AccessDeniedException(
                    "User is not assigned to a healthcare facility"
            );
        }
    }

    private void validateDoctorFacilityAssignment(
            UUID doctorId,
            UUID facilityId
    ) {

        if (!hasActiveFacilityAssignment(doctorId, facilityId)) {
            throw new AccessDeniedException(
                    "Doctor is not actively assigned to your healthcare facility"
            );
        }
    }

    private boolean hasActiveFacilityAssignment(
            UUID doctorId,
            UUID facilityId
    ) {

        return assignmentRepository
                .findByDoctorIdAndFacilityId(doctorId, facilityId)
                .filter(assignment ->
                        "ACTIVE".equalsIgnoreCase(
                                assignment.getStatus()
                        )
                                && assignment.getUnassignedAt() == null
                )
                .isPresent();
    }

    private User getAuthenticatedUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {

            throw new AccessDeniedException(
                    "Authentication required"
            );
        }

        UUID userId;

        try {
            userId = UUID.fromString(authentication.getName());

        } catch (IllegalArgumentException exception) {

            throw new AccessDeniedException(
                    "Invalid authenticated user ID"
            );
        }

        return userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"
                        )
                );
    }

    private String getRoleName(UUID roleId) {

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Role not found")
                );

        return role.getRoleName()
                .trim()
                .toUpperCase(Locale.ROOT);
    }
}
