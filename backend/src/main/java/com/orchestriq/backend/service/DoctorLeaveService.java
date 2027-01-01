
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.DoctorLeaveRequest;
import com.orchestriq.backend.dto.DoctorLeaveResponse;
import com.orchestriq.backend.dto.DoctorLeaveReviewRequest;

import com.orchestriq.backend.entity.Doctor;
import com.orchestriq.backend.entity.DoctorHospitalAssignment;
import com.orchestriq.backend.entity.DoctorLeave;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.exception.ResourceNotFoundException;

import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;
import com.orchestriq.backend.repository.DoctorLeaveRepository;
import com.orchestriq.backend.repository.DoctorRepository;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class DoctorLeaveService {

    private final DoctorLeaveRepository leaveRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorHospitalAssignmentRepository assignmentRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public DoctorLeaveService(
            DoctorLeaveRepository leaveRepository,
            DoctorRepository doctorRepository,
            DoctorHospitalAssignmentRepository assignmentRepository,
            HealthcareFacilityRepository facilityRepository,
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.leaveRepository = leaveRepository;
        this.doctorRepository = doctorRepository;
        this.assignmentRepository = assignmentRepository;
        this.facilityRepository = facilityRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    // --------------------------------------------------
    // 1. SUBMIT LEAVE REQUEST
    // --------------------------------------------------

    public DoctorLeaveResponse submitLeaveRequest(
            DoctorLeaveRequest request
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        Doctor doctor = doctorRepository.findById(request.doctorId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found")
                );

        if (!"ACTIVE".equalsIgnoreCase(doctor.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot submit leave for an inactive doctor"
            );
        }

        if (!facilityRepository.existsById(request.facilityId())) {
            throw new ResourceNotFoundException(
                    "Healthcare facility not found"
            );
        }

        validateSubmissionPermission(
                requester,
                role,
                doctor,
                request.facilityId()
        );

        validateActiveFacilityAssignment(
                doctor.getDoctorId(),
                request.facilityId()
        );

        validateNoApprovedLeaveConflict(
                doctor.getDoctorId(),
                request.facilityId(),
                request.startDate(),
                request.endDate(),
                request.leaveType(),
                request.startTime(),
                request.endTime()
        );

        DoctorLeave leave = DoctorLeave.create(
                doctor.getDoctorId(),
                request.facilityId(),
                request.leaveType().trim().toUpperCase(Locale.ROOT),
                request.startDate(),
                request.endDate(),
                request.startTime(),
                request.endTime(),
                request.reason().trim(),
                requester.getUserId()
        );

        return DoctorLeaveResponse.from(
                leaveRepository.saveAndFlush(leave)
        );
    }

    // --------------------------------------------------
    // 2. REVIEW LEAVE REQUEST
    // --------------------------------------------------

    public DoctorLeaveResponse reviewLeaveRequest(
            UUID leaveId,
            DoctorLeaveReviewRequest request
    ) {

        User reviewer = getAuthenticatedUser();
        String role = getRoleName(reviewer.getRoleId());

        validateAdministratorPermission(role);

        DoctorLeave leave = getLeave(leaveId);

        validateLeaveManagementAccess(
                reviewer,
                role,
                leave
        );

        if (!DoctorLeave.PENDING.equalsIgnoreCase(leave.getStatus())) {
            throw new IllegalArgumentException(
                    "Only pending leave requests can be reviewed"
            );
        }

        String decision = request.decision()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (DoctorLeave.APPROVED.equals(decision)) {

            validateActiveFacilityAssignment(
                    leave.getDoctorId(),
                    leave.getFacilityId()
            );

            validateNoApprovedLeaveConflict(
                    leave.getDoctorId(),
                    leave.getFacilityId(),
                    leave.getStartDate(),
                    leave.getEndDate(),
                    leave.getLeaveType(),
                    leave.getStartTime(),
                    leave.getEndTime()
            );

            leave.approve(
                    reviewer.getUserId(),
                    normalizeRemarks(request.remarks())
            );

        } else if (DoctorLeave.REJECTED.equals(decision)) {

            leave.reject(
                    reviewer.getUserId(),
                    normalizeRemarks(request.remarks())
            );

        } else {

            throw new IllegalArgumentException(
                    "Invalid leave review decision"
            );
        }

        return DoctorLeaveResponse.from(
                leaveRepository.saveAndFlush(leave)
        );
    }

    // --------------------------------------------------
    // 3. CANCEL LEAVE REQUEST
    // --------------------------------------------------

    public DoctorLeaveResponse cancelLeaveRequest(UUID leaveId) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        DoctorLeave leave = getLeave(leaveId);

        if ("DOCTOR".equals(role)) {

            Doctor doctor = doctorRepository.findByUserId(
                            requester.getUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Doctor profile not found"
                            )
                    );

            if (!doctor.getDoctorId().equals(leave.getDoctorId())) {
                throw new AccessDeniedException(
                        "Doctors can only cancel their own leave requests"
                );
            }

            if (!DoctorLeave.PENDING.equalsIgnoreCase(leave.getStatus())) {
                throw new IllegalArgumentException(
                        "Doctors can only cancel pending leave requests"
                );
            }

        } else if ("HOSPITAL_ADMIN".equals(role)
                || "DISTRICT_ADMIN".equals(role)) {

            validateAdministratorPermission(role);

            validateLeaveManagementAccess(
                    requester,
                    role,
                    leave
            );

            if (!DoctorLeave.PENDING.equalsIgnoreCase(leave.getStatus())
                    && !DoctorLeave.APPROVED.equalsIgnoreCase(
                    leave.getStatus()
            )) {

                throw new IllegalArgumentException(
                        "Only pending or approved leave can be cancelled"
                );
            }

        } else {

            throw new AccessDeniedException(
                    "You are not allowed to cancel doctor leave"
            );
        }

        leave.cancel();

        return DoctorLeaveResponse.from(
                leaveRepository.saveAndFlush(leave)
        );
    }

    // --------------------------------------------------
    // 4. GET DOCTOR LEAVE REQUESTS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DoctorLeaveResponse> getDoctorLeaves(UUID doctorId) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found")
                );

        validateDoctorReadAccess(
                requester,
                role,
                doctor
        );

        List<DoctorLeave> leaves =
                leaveRepository.findAllByDoctorIdOrderByStartDateAsc(
                        doctorId
                );

        if ("HOSPITAL_ADMIN".equals(role)) {

            leaves = leaves.stream()
                    .filter(leave ->
                            leave.getFacilityId().equals(
                                    requester.getFacilityId()
                            )
                    )
                    .toList();
        }

        return leaves.stream()
                .map(DoctorLeaveResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 5. GET FACILITY LEAVE REQUESTS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DoctorLeaveResponse> getFacilityLeaves(
            UUID facilityId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        if (!facilityRepository.existsById(facilityId)) {
            throw new ResourceNotFoundException(
                    "Healthcare facility not found"
            );
        }

        validateFacilityAccess(
                requester,
                role,
                facilityId
        );

        return leaveRepository
                .findAllByFacilityIdOrderByStartDateAsc(facilityId)
                .stream()
                .map(DoctorLeaveResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 6. GET LEAVE BY ID
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public DoctorLeaveResponse getLeaveById(UUID leaveId) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        DoctorLeave leave = getLeave(leaveId);

        if ("DOCTOR".equals(role)) {

            Doctor doctor = doctorRepository.findByUserId(
                            requester.getUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Doctor profile not found"
                            )
                    );

            if (!doctor.getDoctorId().equals(leave.getDoctorId())) {
                throw new AccessDeniedException(
                        "Doctors can only view their own leave requests"
                );
            }

        } else {

            validateLeaveReadAccess(
                    requester,
                    role,
                    leave
            );
        }

        return DoctorLeaveResponse.from(leave);
    }

    // --------------------------------------------------
    // 7. ACCESS CONTROL
    // --------------------------------------------------

    private void validateSubmissionPermission(
            User requester,
            String role,
            Doctor doctor,
            UUID facilityId
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            validateHospitalFacility(requester);

            if (!requester.getFacilityId().equals(facilityId)) {
                throw new AccessDeniedException(
                        "You cannot submit leave for another facility"
                );
            }

            return;
        }

        if ("DOCTOR".equals(role)) {

            Doctor requesterDoctor = doctorRepository.findByUserId(
                            requester.getUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Doctor profile not found"
                            )
                    );

            if (!requesterDoctor.getDoctorId().equals(
                    doctor.getDoctorId()
            )) {
                throw new AccessDeniedException(
                        "Doctors can only submit their own leave requests"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to submit doctor leave requests"
        );
    }

    private void validateAdministratorPermission(String role) {

        if (!"DISTRICT_ADMIN".equals(role)
                && !"HOSPITAL_ADMIN".equals(role)) {

            throw new AccessDeniedException(
                    "Only District Admin or Hospital Admin can review leave"
            );
        }
    }

    private void validateDoctorReadAccess(
            User requester,
            String role,
            Doctor doctor
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            validateHospitalFacility(requester);

            if (!hasActiveFacilityAssignment(
                    doctor.getDoctorId(),
                    requester.getFacilityId()
            )) {
                throw new AccessDeniedException(
                        "Doctor is not assigned to your healthcare facility"
                );
            }

            return;
        }

        if ("DOCTOR".equals(role)) {

            Doctor requesterDoctor = doctorRepository.findByUserId(
                            requester.getUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Doctor profile not found"
                            )
                    );

            if (!requesterDoctor.getDoctorId().equals(
                    doctor.getDoctorId()
            )) {
                throw new AccessDeniedException(
                        "Doctors can only view their own leave requests"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to view doctor leave requests"
        );
    }

    private void validateLeaveManagementAccess(
            User requester,
            String role,
            DoctorLeave leave
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            validateHospitalFacility(requester);

            if (!requester.getFacilityId().equals(
                    leave.getFacilityId()
            )) {
                throw new AccessDeniedException(
                        "You cannot manage leave outside your facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to manage doctor leave"
        );
    }

    private void validateLeaveReadAccess(
            User requester,
            String role,
            DoctorLeave leave
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            validateHospitalFacility(requester);

            if (!requester.getFacilityId().equals(
                    leave.getFacilityId()
            )) {
                throw new AccessDeniedException(
                        "You cannot view leave outside your facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to view doctor leave"
        );
    }

    private void validateFacilityAccess(
            User requester,
            String role,
            UUID facilityId
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            validateHospitalFacility(requester);

            if (!requester.getFacilityId().equals(facilityId)) {
                throw new AccessDeniedException(
                        "You cannot access leave outside your facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to view facility leave"
        );
    }

    // --------------------------------------------------
    // 8. LEAVE CONFLICT VALIDATION
    // --------------------------------------------------

    private void validateNoApprovedLeaveConflict(
            UUID doctorId,
            UUID facilityId,
            LocalDate startDate,
            LocalDate endDate,
            String leaveType,
            java.time.LocalTime startTime,
            java.time.LocalTime endTime
    ) {

        List<DoctorLeave> approvedLeaves =
                leaveRepository.findApprovedLeavesOverlappingDateRange(
                        doctorId,
                        facilityId,
                        startDate,
                        endDate
                );

        for (DoctorLeave existing : approvedLeaves) {

            if (DoctorLeave.FULL_DAY.equals(existing.getLeaveType())) {

                throw new IllegalArgumentException(
                        "Doctor already has an approved full-day leave "
                                + "during the requested period"
                );
            }

            if (DoctorLeave.FULL_DAY.equals(leaveType)) {

                throw new IllegalArgumentException(
                        "Requested full-day leave conflicts with "
                                + "an existing approved partial-day leave"
                );
            }

            boolean sameDate = existing.getStartDate().equals(startDate);

            boolean timeOverlap = sameDate
                    && startTime.isBefore(existing.getEndTime())
                    && endTime.isAfter(existing.getStartTime());

            if (timeOverlap) {

                throw new IllegalArgumentException(
                        "Doctor already has an overlapping approved leave"
                );
            }
        }
    }

    // --------------------------------------------------
    // 9. FACILITY ASSIGNMENT VALIDATION
    // --------------------------------------------------

    private void validateActiveFacilityAssignment(
            UUID doctorId,
            UUID facilityId
    ) {

        if (!hasActiveFacilityAssignment(doctorId, facilityId)) {

            throw new IllegalArgumentException(
                    "Doctor does not have an active assignment "
                            + "to the selected healthcare facility"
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

    // --------------------------------------------------
    // 10. COMMON HELPERS
    // --------------------------------------------------

    private DoctorLeave getLeave(UUID leaveId) {

        return leaveRepository.findById(leaveId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Doctor leave request not found"
                        )
                );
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

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"
                        )
                );

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "Inactive users cannot access doctor leave"
            );
        }

        return user;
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

    private void validateHospitalFacility(User requester) {

        if (requester.getFacilityId() == null) {
            throw new AccessDeniedException(
                    "User is not assigned to a healthcare facility"
            );
        }
    }

    private String normalizeRemarks(String remarks) {

        if (remarks == null || remarks.isBlank()) {
            return null;
        }

        return remarks.trim();
    }
}
