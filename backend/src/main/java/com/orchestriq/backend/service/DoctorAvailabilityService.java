
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.DoctorAvailabilityResponse;
import com.orchestriq.backend.dto.DoctorAvailabilityResponse.DailyAvailability;
import com.orchestriq.backend.dto.DoctorAvailabilityResponse.TimeInterval;

import com.orchestriq.backend.entity.Doctor;
import com.orchestriq.backend.entity.DoctorHospitalAssignment;
import com.orchestriq.backend.entity.DoctorLeave;
import com.orchestriq.backend.entity.DoctorSchedule;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.exception.ResourceNotFoundException;

import com.orchestriq.backend.repository.DoctorRepository;
import com.orchestriq.backend.repository.DoctorScheduleRepository;
import com.orchestriq.backend.repository.DoctorLeaveRepository;
import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.UserRepository;
import com.orchestriq.backend.repository.RoleRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DoctorAvailabilityService {

    private static final int MAX_RANGE_DAYS = 31;

    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final DoctorLeaveRepository leaveRepository;
    private final DoctorHospitalAssignmentRepository assignmentRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public DoctorAvailabilityService(
            DoctorRepository doctorRepository,
            DoctorScheduleRepository scheduleRepository,
            DoctorLeaveRepository leaveRepository,
            DoctorHospitalAssignmentRepository assignmentRepository,
            HealthcareFacilityRepository facilityRepository,
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.doctorRepository = doctorRepository;
        this.scheduleRepository = scheduleRepository;
        this.leaveRepository = leaveRepository;
        this.assignmentRepository = assignmentRepository;
        this.facilityRepository = facilityRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    public DoctorAvailabilityResponse getAvailability(
            UUID doctorId,
            UUID facilityId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        validateDateRange(startDate, endDate);

        User requester = getAuthenticatedUser();
        String role = getRoleName(requester.getRoleId());

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found")
                );

        if (!"ACTIVE".equalsIgnoreCase(doctor.getStatus())) {
            throw new IllegalArgumentException(
                    "Availability cannot be checked for an inactive doctor"
            );
        }

        if (!facilityRepository.existsById(facilityId)) {
            throw new ResourceNotFoundException(
                    "Healthcare facility not found"
            );
        }

        validateReadAccess(requester, role, doctor, facilityId);

        List<DoctorSchedule> schedules =
                scheduleRepository.findAllByDoctorIdAndFacilityIdAndStatus(
                        doctorId,
                        facilityId,
                        "ACTIVE"
                );

        List<DoctorLeave> approvedLeaves =
                leaveRepository.findApprovedLeavesOverlappingDateRange(
                        doctorId,
                        facilityId,
                        startDate,
                        endDate
                );

        List<DailyAvailability> dailyResults = new ArrayList<>();

        LocalDate currentDate = startDate;

        while (!currentDate.isAfter(endDate)) {

            final LocalDate availabilityDate = currentDate;

            DayOfWeek requestedDay = currentDate.getDayOfWeek();

            List<DoctorSchedule> applicableSchedules = schedules.stream()
                    .filter(schedule ->
                            schedule.getDayOfWeek().equalsIgnoreCase(
                                    requestedDay.name()
                            )
                    )
                    .filter(schedule ->
                            !availabilityDate.isBefore(schedule.getEffectiveFrom())
                    )
                    .filter(schedule ->
                            schedule.getEffectiveUntil() == null
                                    || !availabilityDate.isAfter(schedule.getEffectiveUntil())
                    )
                    .toList();

            List<DoctorLeave> applicableLeaves = approvedLeaves.stream()
                    .filter(leave ->
                            !availabilityDate.isBefore(leave.getStartDate())
                                    && !availabilityDate.isAfter(leave.getEndDate())
                    )
                    .toList();

            List<TimeInterval> scheduledIntervals =
                    applicableSchedules.stream()
                            .map(schedule -> new TimeInterval(
                                    schedule.getStartTime(),
                                    schedule.getEndTime()
                            ))
                            .toList();

            List<TimeInterval> leaveIntervals = new ArrayList<>();

            boolean fullDayLeave = applicableLeaves.stream()
                    .anyMatch(leave ->
                            DoctorLeave.FULL_DAY.equals(leave.getLeaveType())
                    );

            if (fullDayLeave) {

                leaveIntervals.addAll(scheduledIntervals);

            } else {

                for (DoctorLeave leave : applicableLeaves) {

                    if (DoctorLeave.PARTIAL_DAY.equals(leave.getLeaveType())) {

                        TimeInterval leaveInterval = new TimeInterval(
                                leave.getStartTime(),
                                leave.getEndTime()
                        );

                        for (TimeInterval schedule : scheduledIntervals) {

                            LocalTime overlapStart =
                                    schedule.startTime().isAfter(leaveInterval.startTime())
                                            ? schedule.startTime()
                                            : leaveInterval.startTime();

                            LocalTime overlapEnd =
                                    schedule.endTime().isBefore(leaveInterval.endTime())
                                            ? schedule.endTime()
                                            : leaveInterval.endTime();

                            if (overlapStart.isBefore(overlapEnd)) {

                                leaveIntervals.add(new TimeInterval(
                                        overlapStart,
                                        overlapEnd
                                ));
                            }
                        }
                    }
                }
            }

            List<TimeInterval> availableIntervals =
                    fullDayLeave
                            ? List.of()
                            : subtractLeave(
                            scheduledIntervals,
                            leaveIntervals
                    );

            String status;

            if (scheduledIntervals.isEmpty()) {
                status = "NOT_SCHEDULED";
            } else if (availableIntervals.isEmpty()) {
                status = "UNAVAILABLE";
            } else if (leaveIntervals.isEmpty()) {
                status = "AVAILABLE";
            } else {
                status = "PARTIALLY_AVAILABLE";
            }

            dailyResults.add(new DailyAvailability(
                    currentDate,
                    status,
                    scheduledIntervals,
                    availableIntervals,
                    leaveIntervals
            ));

            currentDate = currentDate.plusDays(1);
        }

        return new DoctorAvailabilityResponse(
                doctorId,
                facilityId,
                startDate,
                endDate,
                dailyResults
        );
    }

    private List<TimeInterval> subtractLeave(
            List<TimeInterval> scheduledIntervals,
            List<TimeInterval> leaveIntervals
    ) {

        List<TimeInterval> available = new ArrayList<>();

        for (TimeInterval schedule : scheduledIntervals) {

            List<TimeInterval> remaining = new ArrayList<>();
            remaining.add(schedule);

            for (TimeInterval leave : leaveIntervals) {

                List<TimeInterval> next = new ArrayList<>();

                for (TimeInterval interval : remaining) {

                    LocalTime overlapStart =
                            interval.startTime().isAfter(leave.startTime())
                                    ? interval.startTime()
                                    : leave.startTime();

                    LocalTime overlapEnd =
                            interval.endTime().isBefore(leave.endTime())
                                    ? interval.endTime()
                                    : leave.endTime();

                    if (!overlapStart.isBefore(overlapEnd)) {
                        next.add(interval);
                        continue;
                    }

                    if (interval.startTime().isBefore(overlapStart)) {
                        next.add(new TimeInterval(
                                interval.startTime(),
                                overlapStart
                        ));
                    }

                    if (overlapEnd.isBefore(interval.endTime())) {
                        next.add(new TimeInterval(
                                overlapEnd,
                                interval.endTime()
                        ));
                    }
                }

                remaining = next;
            }

            available.addAll(remaining);
        }

        return available.stream()
                .sorted((first, second) ->
                        first.startTime().compareTo(second.startTime())
                )
                .toList();
    }

    private void validateDateRange(
            LocalDate startDate,
            LocalDate endDate
    ) {

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Start date and end date are required"
            );
        }

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "End date must be on or after start date"
            );
        }

        long duration =
                ChronoUnit.DAYS.between(startDate, endDate) + 1;

        if (duration > MAX_RANGE_DAYS) {
            throw new IllegalArgumentException(
                    "Availability date range cannot exceed 31 days"
            );
        }
    }

    private void validateReadAccess(
            User requester,
            String role,
            Doctor doctor,
            UUID facilityId
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            validateActiveAssignment(doctor.getDoctorId(), facilityId);
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)
                || "HOSPITAL_STAFF".equals(role)) {

            validateHospitalFacility(requester);

            if (!facilityId.equals(requester.getFacilityId())) {
                throw new AccessDeniedException(
                        "You cannot view availability outside your facility"
                );
            }

            validateActiveAssignment(doctor.getDoctorId(), facilityId);
            return;
        }

        if ("DOCTOR".equals(role)) {

            Doctor requesterDoctor = doctorRepository
                    .findByUserId(requester.getUserId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Doctor profile not found"
                            )
                    );

            if (!requesterDoctor.getDoctorId().equals(doctor.getDoctorId())) {
                throw new AccessDeniedException(
                        "Doctors can only view their own availability"
                );
            }

            validateActiveAssignment(doctor.getDoctorId(), facilityId);
            return;
        }

        throw new AccessDeniedException(
                "You are not allowed to view doctor availability"
        );
    }

    private void validateActiveAssignment(
            UUID doctorId,
            UUID facilityId
    ) {

        boolean assigned = assignmentRepository
                .findByDoctorIdAndFacilityId(doctorId, facilityId)
                .filter(assignment ->
                        "ACTIVE".equalsIgnoreCase(assignment.getStatus())
                                && assignment.getUnassignedAt() == null
                )
                .isPresent();

        if (!assigned) {
            throw new IllegalArgumentException(
                    "Doctor does not have an active assignment "
                            + "to the selected healthcare facility"
            );
        }
    }

    private void validateHospitalFacility(User requester) {

        if (requester.getFacilityId() == null) {
            throw new AccessDeniedException(
                    "User is not assigned to a healthcare facility"
            );
        }
    }

    private User getAuthenticatedUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {

            throw new AccessDeniedException("Authentication required");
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
                    "Inactive users cannot access doctor availability"
            );
        }

        return user;
    }

    private String getRoleName(UUID roleId) {

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Role not found")
                );

        return role.getRoleName().trim().toUpperCase(Locale.ROOT);
    }
}
