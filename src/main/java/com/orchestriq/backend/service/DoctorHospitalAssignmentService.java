
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.AssignDoctorRequest;
import com.orchestriq.backend.dto.DoctorHospitalAssignmentResponse;

import com.orchestriq.backend.entity.Doctor;
import com.orchestriq.backend.entity.DoctorHospitalAssignment;
import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;
import com.orchestriq.backend.repository.DoctorRepository;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;

import com.orchestriq.backend.exception.DuplicateResourceException;
import com.orchestriq.backend.exception.ResourceNotFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class DoctorHospitalAssignmentService {

    private final DoctorHospitalAssignmentRepository assignmentRepository;
    private final DoctorRepository doctorRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public DoctorHospitalAssignmentService(
            DoctorHospitalAssignmentRepository assignmentRepository,
            DoctorRepository doctorRepository,
            HealthcareFacilityRepository facilityRepository,
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.assignmentRepository = assignmentRepository;
        this.doctorRepository = doctorRepository;
        this.facilityRepository = facilityRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    // --------------------------------------------------
    // 1. ASSIGN DOCTOR TO HEALTHCARE FACILITY
    // --------------------------------------------------

    public DoctorHospitalAssignmentResponse assignDoctor(
            AssignDoctorRequest request
    ) {

        User requester = getAuthenticatedUser();
        String requesterRole = getRoleName(requester.getRoleId());

        validateAssignmentPermission(requester, requesterRole, request.facilityId());

        // Validate doctor
        Doctor doctor = doctorRepository.findById(request.doctorId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found")
                );

        if (!"ACTIVE".equalsIgnoreCase(doctor.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot assign an inactive doctor"
            );
        }

        // Validate healthcare facility
        HealthcareFacility facility = facilityRepository.findById(
                        request.facilityId()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Healthcare facility not found"
                        )
                );

        if (!"ACTIVE".equalsIgnoreCase(facility.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot assign doctors to an inactive healthcare facility"
            );
        }

        // Check existing assignment
        var existingAssignment =
                assignmentRepository.findByDoctorIdAndFacilityId(
                        request.doctorId(),
                        request.facilityId()
                );

        if (existingAssignment.isPresent()) {

            DoctorHospitalAssignment assignment =
                    existingAssignment.get();

            if ("ACTIVE".equalsIgnoreCase(assignment.getStatus())) {
                throw new DuplicateResourceException(
                        "Doctor is already assigned to this healthcare facility"
                );
            }

            // Reactivate previously inactive assignment
            assignment.reactivate(requester.getUserId());

            return DoctorHospitalAssignmentResponse.from(
                    assignmentRepository.save(assignment)
            );
        }

        // Create new assignment
        DoctorHospitalAssignment assignment =
                DoctorHospitalAssignment.create(
                        request.doctorId(),
                        request.facilityId(),
                        requester.getUserId()
                );

        DoctorHospitalAssignment savedAssignment =
                assignmentRepository.save(assignment);

        return DoctorHospitalAssignmentResponse.from(savedAssignment);
    }

    // --------------------------------------------------
    // 2. GET DOCTOR ASSIGNMENTS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DoctorHospitalAssignmentResponse> getDoctorAssignments(
            UUID doctorId
    ) {

        User requester = getAuthenticatedUser();
        String requesterRole = getRoleName(requester.getRoleId());

        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor not found");
        }

        List<DoctorHospitalAssignment> assignments;

        if ("DISTRICT_ADMIN".equals(requesterRole)) {

            assignments = assignmentRepository.findAllByDoctorId(doctorId);

        } else if ("HOSPITAL_ADMIN".equals(requesterRole)) {

            validateHospitalAdminFacility(requester);

            assignments = assignmentRepository
                    .findByDoctorIdAndFacilityId(
                            doctorId,
                            requester.getFacilityId()
                    )
                    .map(List::of)
                    .orElseGet(List::of);

        } else {

            throw new AccessDeniedException(
                    "You are not allowed to view doctor assignments"
            );
        }

        return assignments.stream()
                .map(DoctorHospitalAssignmentResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 3. GET FACILITY DOCTOR ASSIGNMENTS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DoctorHospitalAssignmentResponse> getFacilityAssignments(
            UUID facilityId
    ) {

        User requester = getAuthenticatedUser();
        String requesterRole = getRoleName(requester.getRoleId());

        validateAssignmentPermission(requester, requesterRole, facilityId);

        if (!facilityRepository.existsById(facilityId)) {
            throw new ResourceNotFoundException(
                    "Healthcare facility not found"
            );
        }

        return assignmentRepository.findAllByFacilityId(facilityId)
                .stream()
                .map(DoctorHospitalAssignmentResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 4. DEACTIVATE DOCTOR ASSIGNMENT
    // --------------------------------------------------

    public DoctorHospitalAssignmentResponse deactivateAssignment(
            UUID assignmentId
    ) {

        User requester = getAuthenticatedUser();
        String requesterRole = getRoleName(requester.getRoleId());

        DoctorHospitalAssignment assignment =
                assignmentRepository.findById(assignmentId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Doctor assignment not found"
                                )
                        );

        validateAssignmentPermission(
                requester,
                requesterRole,
                assignment.getFacilityId()
        );

        if ("INACTIVE".equalsIgnoreCase(assignment.getStatus())) {
            throw new IllegalArgumentException(
                    "Doctor assignment is already inactive"
            );
        }

        assignment.deactivate();

        return DoctorHospitalAssignmentResponse.from(
                assignmentRepository.saveAndFlush(assignment)
        );
    }

    // --------------------------------------------------
    // 5. REACTIVATE DOCTOR ASSIGNMENT
    // --------------------------------------------------

    public DoctorHospitalAssignmentResponse reactivateAssignment(
            UUID assignmentId
    ) {

        User requester = getAuthenticatedUser();
        String requesterRole = getRoleName(requester.getRoleId());

        DoctorHospitalAssignment assignment =
                assignmentRepository.findById(assignmentId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Doctor assignment not found"
                                )
                        );

        validateAssignmentPermission(
                requester,
                requesterRole,
                assignment.getFacilityId()
        );

        if ("ACTIVE".equalsIgnoreCase(assignment.getStatus())) {
            throw new DuplicateResourceException(
                    "Doctor assignment is already active"
            );
        }

        Doctor doctor = doctorRepository.findById(
                        assignment.getDoctorId()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found")
                );

        if (!"ACTIVE".equalsIgnoreCase(doctor.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot reactivate assignment for an inactive doctor"
            );
        }

        HealthcareFacility facility = facilityRepository.findById(
                        assignment.getFacilityId()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Healthcare facility not found"
                        )
                );

        if (!"ACTIVE".equalsIgnoreCase(facility.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot reactivate assignment for an inactive healthcare facility"
            );
        }

        assignment.reactivate(requester.getUserId());

        return DoctorHospitalAssignmentResponse.from(
                assignmentRepository.saveAndFlush(assignment)
        );
    }

    // --------------------------------------------------
    // COMMON VALIDATION METHODS
    // --------------------------------------------------

    private void validateAssignmentPermission(
            User requester,
            String requesterRole,
            UUID facilityId
    ) {

        if ("DISTRICT_ADMIN".equals(requesterRole)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(requesterRole)) {

            validateHospitalAdminFacility(requester);

            if (!facilityId.equals(requester.getFacilityId())) {
                throw new AccessDeniedException(
                        "Hospital Admin can only manage assignments within their own facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to manage doctor assignments"
        );
    }


    private void validateHospitalAdminFacility(User requester) {

        if (requester.getFacilityId() == null) {
            throw new AccessDeniedException(
                    "Hospital Admin is not assigned to a healthcare facility"
            );
        }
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

        return role.getRoleName().toUpperCase(Locale.ROOT);
    }
}
