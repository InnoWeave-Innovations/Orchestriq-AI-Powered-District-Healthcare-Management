
package com.orchestriq.backend.service;
import java.sql.SQLException;

import com.orchestriq.backend.dto.DoctorScheduleRequest;
import com.orchestriq.backend.dto.DoctorScheduleResponse;

import com.orchestriq.backend.entity.Doctor;
import com.orchestriq.backend.entity.DoctorHospitalAssignment;
import com.orchestriq.backend.entity.DoctorSchedule;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.exception.DuplicateResourceException;
import com.orchestriq.backend.exception.ResourceNotFoundException;

import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;
import com.orchestriq.backend.repository.DoctorRepository;
import com.orchestriq.backend.repository.DoctorScheduleRepository;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.RoleRepository;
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
public class DoctorScheduleService {

    private static final String OVERLAP_CONSTRAINT =
            "doctor_schedules_no_overlap";

    private final DoctorScheduleRepository scheduleRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorHospitalAssignmentRepository assignmentRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public DoctorScheduleService(
            DoctorScheduleRepository scheduleRepository,
            DoctorRepository doctorRepository,
            DoctorHospitalAssignmentRepository assignmentRepository,
            HealthcareFacilityRepository facilityRepository,
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.scheduleRepository = scheduleRepository;
        this.doctorRepository = doctorRepository;
        this.assignmentRepository = assignmentRepository;
        this.facilityRepository = facilityRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    // --------------------------------------------------
    // 1. CREATE SCHEDULE
    // --------------------------------------------------

    public DoctorScheduleResponse createSchedule(
            DoctorScheduleRequest request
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
                    "Cannot create a schedule for an inactive doctor"
            );
        }

        if (!facilityRepository.existsById(request.facilityId())) {
            throw new ResourceNotFoundException(
                    "Healthcare facility not found"
            );
        }

        validateFacilityAccess(
                requester,
                role,
                request.facilityId()
        );

        validateActiveFacilityAssignment(
                doctor.getDoctorId(),
                request.facilityId()
        );

        DoctorSchedule schedule = DoctorSchedule.create(
                doctor.getDoctorId(),
                request.facilityId(),
                request.dayOfWeek().trim().toUpperCase(Locale.ROOT),
                request.startTime(),
                request.endTime(),
                request.effectiveFrom(),
                request.effectiveUntil(),
                requester.getUserId()
        );

        return saveSchedule(schedule);
    }

    // --------------------------------------------------
    // 2. GET SCHEDULES BY DOCTOR
    // --------------------------------------------------


    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> getDoctorSchedules(
            UUID doctorId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor not found");
        }

        validateDoctorReadAccess(requester, role, doctorId);

        List<DoctorSchedule> schedules =
                scheduleRepository.findAllByDoctorId(doctorId);

        if ("HOSPITAL_ADMIN".equals(role)
                || "HOSPITAL_STAFF".equals(role)) {

            schedules = schedules.stream()
                    .filter(schedule ->
                            schedule.getFacilityId().equals(
                                    requester.getFacilityId()
                            )
                    )
                    .toList();
        }

        return schedules.stream()
                .map(DoctorScheduleResponse::from)
                .toList();
    }


    // --------------------------------------------------
    // 3. GET SCHEDULES BY FACILITY
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> getFacilitySchedules(
            UUID facilityId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        if (!facilityRepository.existsById(facilityId)) {
            throw new ResourceNotFoundException(
                    "Healthcare facility not found"
            );
        }

        if ("DOCTOR".equals(role)) {
            throw new AccessDeniedException(
                    "Doctors can only view their own schedules"
            );
        }

        if (!"DISTRICT_ADMIN".equals(role)
                && !"HOSPITAL_ADMIN".equals(role)
                && !"HOSPITAL_STAFF".equals(role)) {

            throw new AccessDeniedException(
                    "You are not allowed to view facility schedules"
            );
        }

        validateFacilityAccess(
                requester,
                role,
                facilityId
        );

        return scheduleRepository.findAllByFacilityId(facilityId)
                .stream()
                .map(DoctorScheduleResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 4. GET SCHEDULE BY ID
    // --------------------------------------------------


    @Transactional(readOnly = true)
    public DoctorScheduleResponse getScheduleById(
            UUID scheduleId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        DoctorSchedule schedule = getSchedule(scheduleId);

        if ("HOSPITAL_ADMIN".equals(role)
                || "HOSPITAL_STAFF".equals(role)) {

            validateHospitalFacility(requester);

            if (!schedule.getFacilityId().equals(
                    requester.getFacilityId()
            )) {

                throw new AccessDeniedException(
                        "You are not allowed to access schedules "
                                + "outside your healthcare facility"
                );
            }

            validateActiveFacilityAssignment(
                    schedule.getDoctorId(),
                    schedule.getFacilityId()
            );

        } else {

            validateDoctorReadAccess(
                    requester,
                    role,
                    schedule.getDoctorId()
            );
        }

        return DoctorScheduleResponse.from(schedule);
    }


    // --------------------------------------------------
    // 5. DEACTIVATE SCHEDULE
    // --------------------------------------------------

    public DoctorScheduleResponse deactivateSchedule(
            UUID scheduleId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        validateManagementPermission(requester, role);

        DoctorSchedule schedule = getSchedule(scheduleId);

        validateScheduleManagementAccess(
                requester,
                role,
                schedule
        );

        if ("INACTIVE".equalsIgnoreCase(schedule.getStatus())) {
            throw new IllegalArgumentException(
                    "Doctor schedule is already inactive"
            );
        }

        schedule.deactivate();

        return DoctorScheduleResponse.from(
                scheduleRepository.saveAndFlush(schedule)
        );
    }

    // --------------------------------------------------
    // 6. REACTIVATE SCHEDULE
    // --------------------------------------------------

    public DoctorScheduleResponse reactivateSchedule(
            UUID scheduleId
    ) {

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        validateManagementPermission(requester, role);

        DoctorSchedule schedule = getSchedule(scheduleId);

        validateScheduleManagementAccess(
                requester,
                role,
                schedule
        );

        if ("ACTIVE".equalsIgnoreCase(schedule.getStatus())) {
            throw new IllegalArgumentException(
                    "Doctor schedule is already active"
            );
        }

        Doctor doctor = doctorRepository.findById(
                        schedule.getDoctorId()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found")
                );

        if (!"ACTIVE".equalsIgnoreCase(doctor.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot reactivate a schedule for an inactive doctor"
            );
        }

        validateActiveFacilityAssignment(
                schedule.getDoctorId(),
                schedule.getFacilityId()
        );

        schedule.reactivate();

        return saveSchedule(schedule);
    }

    // --------------------------------------------------
    // 7. SAVE WITH OVERLAP CONSTRAINT HANDLING
    // --------------------------------------------------

    private DoctorScheduleResponse saveSchedule(
            DoctorSchedule schedule
    ) {

        try {

            return DoctorScheduleResponse.from(
                    scheduleRepository.saveAndFlush(schedule)
            );

        } catch (DataIntegrityViolationException exception) {

            if (isScheduleOverlapViolation(exception)) {

                throw new DuplicateResourceException(
                        "Doctor already has an overlapping active schedule"
                );
            }

            throw exception;
        }
    }

    private boolean isScheduleOverlapViolation(
            DataIntegrityViolationException exception
    ) {

        Throwable cause = exception;

        while (cause != null) {

            // PostgreSQL exclusion constraint violation
            if (cause instanceof SQLException sqlException) {

                if ("23P01".equals(sqlException.getSQLState())) {
                    return true;
                }
            }

            // Hibernate constraint name check
            if (cause instanceof ConstraintViolationException violation) {

                if (OVERLAP_CONSTRAINT.equals(
                        violation.getConstraintName()
                )) {
                    return true;
                }
            }

            cause = cause.getCause();
        }

        return false;
    }

    // --------------------------------------------------
    // 8. ACCESS CONTROL
    // --------------------------------------------------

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
                "You are not allowed to manage doctor schedules"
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
                        "Doctors can only view their own schedules"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to view doctor schedules"
        );
    }

    private void validateScheduleManagementAccess(
            User requester,
            String role,
            DoctorSchedule schedule
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)) {

            validateHospitalFacility(requester);

            if (!schedule.getFacilityId().equals(
                    requester.getFacilityId()
            )) {

                throw new AccessDeniedException(
                        "You are not allowed to manage schedules "
                                + "outside your healthcare facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to manage doctor schedules"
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

        if ("HOSPITAL_ADMIN".equals(role)
                || "HOSPITAL_STAFF".equals(role)) {

            validateHospitalFacility(requester);

            if (!requester.getFacilityId().equals(facilityId)) {
                throw new AccessDeniedException(
                        "You are not allowed to access schedules "
                                + "outside your healthcare facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to access facility schedules"
        );
    }

    private void validateHospitalFacility(User requester) {

        if (requester.getFacilityId() == null) {
            throw new AccessDeniedException(
                    "User is not assigned to a healthcare facility"
            );
        }
    }

    // --------------------------------------------------
    // 9. DOCTOR-FACILITY ASSIGNMENT VALIDATION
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
    // 10. HELPER METHODS
    // --------------------------------------------------

    private DoctorSchedule getSchedule(UUID scheduleId) {

        return scheduleRepository.findById(scheduleId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Doctor schedule not found"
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
