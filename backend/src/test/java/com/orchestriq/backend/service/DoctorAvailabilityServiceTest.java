
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.DoctorAvailabilityResponse;
import com.orchestriq.backend.dto.DoctorAvailabilityResponse.DailyAvailability;
import com.orchestriq.backend.entity.*;
import com.orchestriq.backend.repository.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DoctorAvailabilityServiceTest {

    @Mock private DoctorRepository doctorRepository;
    @Mock private DoctorScheduleRepository scheduleRepository;
    @Mock private DoctorLeaveRepository leaveRepository;
    @Mock private DoctorHospitalAssignmentRepository assignmentRepository;
    @Mock private HealthcareFacilityRepository facilityRepository;
    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;

    @InjectMocks
    private DoctorAvailabilityService availabilityService;

    private UUID doctorId;
    private UUID facilityId;
    private UUID userId;
    private UUID roleId;

    private LocalDate testDate;

    private Doctor doctor;
    private User requester;
    private Role role;

    @BeforeEach
    void setUp() {

        doctorId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
        userId = UUID.randomUUID();
        roleId = UUID.randomUUID();

        testDate = LocalDate.of(2027, 1, 5);

        doctor = Doctor.create(
                UUID.randomUUID(),
                "DOC-001",
                "REG-001",
                "Tamil Nadu Medical Council",
                "MALE",
                LocalDate.of(1985, 5, 10)
        );

        // Simulate the UUID assigned by JPA during persistence.
        try {
            Field field = Doctor.class.getDeclaredField("doctorId");
            field.setAccessible(true);
            field.set(doctor, doctorId);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(
                    "Unable to initialize test doctor ID",
                    exception
            );
        }

        requester = User.create(
                "District Administrator",
                "admin@test.com",
                "password-hash",
                roleId,
                null,
                null,
                null
        );

        role = mock(Role.class);

        Authentication authentication = mock(Authentication.class);

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void prepareDistrictAdminAccess() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(requester));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(role.getRoleName()).thenReturn("DISTRICT_ADMIN");

        when(doctorRepository.findById(doctorId))
                .thenReturn(Optional.of(doctor));

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn(userId.toString());
    }

    private void prepareFacilityAndAssignmentAccess() {

        when(facilityRepository.existsById(facilityId))
                .thenReturn(true);

        when(assignmentRepository.findByDoctorIdAndFacilityId(
                doctorId,
                facilityId
        )).thenReturn(Optional.of(createAssignment()));
    }

    private DoctorHospitalAssignment createAssignment() {
        return DoctorHospitalAssignment.create(
                doctorId,
                facilityId,
                userId
        );
    }

    private DoctorSchedule createSchedule(
            String day,
            LocalTime start,
            LocalTime end
    ) {
        return DoctorSchedule.create(
                doctorId,
                facilityId,
                day,
                start,
                end,
                testDate.minusDays(30),
                null,
                userId
        );
    }

    private DoctorLeave createFullDayLeave() {

        DoctorLeave leave = DoctorLeave.create(
                doctorId,
                facilityId,
                DoctorLeave.FULL_DAY,
                testDate,
                testDate,
                null,
                null,
                "Full-day leave",
                userId
        );

        leave.approve(userId, "Approved for testing");

        return leave;
    }

    private DoctorLeave createPartialDayLeave(
            LocalTime start,
            LocalTime end
    ) {

        DoctorLeave leave = DoctorLeave.create(
                doctorId,
                facilityId,
                DoctorLeave.PARTIAL_DAY,
                testDate,
                testDate,
                start,
                end,
                "Partial-day leave",
                userId
        );

        leave.approve(userId, "Approved for testing");

        return leave;
    }

    @Test
    void shouldReturnAvailable_whenDoctorHasActiveSchedule() {

        prepareDistrictAdminAccess();
        prepareFacilityAndAssignmentAccess();

        DoctorSchedule schedule = createSchedule(
                "TUESDAY",
                LocalTime.of(9, 0),
                LocalTime.of(13, 0)
        );

        when(scheduleRepository.findAllByDoctorIdAndFacilityIdAndStatus(
                doctorId, facilityId, "ACTIVE"
        )).thenReturn(List.of(schedule));

        when(leaveRepository.findApprovedLeavesOverlappingDateRange(
                doctorId, facilityId, testDate, testDate
        )).thenReturn(List.of());

        DoctorAvailabilityResponse response =
                availabilityService.getAvailability(
                        doctorId, facilityId, testDate, testDate
                );

        DailyAvailability daily = response.availability().get(0);

        assertEquals("AVAILABLE", daily.status());
        assertEquals(1, daily.scheduledIntervals().size());
        assertEquals(1, daily.availableIntervals().size());
        assertTrue(daily.leaveIntervals().isEmpty());
    }

    @Test
    void shouldReturnNotScheduled_whenNoApplicableScheduleExists() {

        prepareDistrictAdminAccess();
        prepareFacilityAndAssignmentAccess();

        when(scheduleRepository.findAllByDoctorIdAndFacilityIdAndStatus(
                doctorId, facilityId, "ACTIVE"
        )).thenReturn(List.of());

        when(leaveRepository.findApprovedLeavesOverlappingDateRange(
                doctorId, facilityId, testDate, testDate
        )).thenReturn(List.of());

        DoctorAvailabilityResponse response =
                availabilityService.getAvailability(
                        doctorId, facilityId, testDate, testDate
                );

        assertEquals(
                "NOT_SCHEDULED",
                response.availability().get(0).status()
        );
    }

    @Test
    void shouldReturnUnavailable_whenDoctorHasFullDayLeave() {

        prepareDistrictAdminAccess();
        prepareFacilityAndAssignmentAccess();

        DoctorSchedule schedule = createSchedule(
                "TUESDAY",
                LocalTime.of(9, 0),
                LocalTime.of(17, 0)
        );

        when(scheduleRepository.findAllByDoctorIdAndFacilityIdAndStatus(
                doctorId, facilityId, "ACTIVE"
        )).thenReturn(List.of(schedule));

        when(leaveRepository.findApprovedLeavesOverlappingDateRange(
                doctorId, facilityId, testDate, testDate
        )).thenReturn(List.of(createFullDayLeave()));

        DoctorAvailabilityResponse response =
                availabilityService.getAvailability(
                        doctorId, facilityId, testDate, testDate
                );

        DailyAvailability daily = response.availability().get(0);

        assertEquals("UNAVAILABLE", daily.status());
        assertTrue(daily.availableIntervals().isEmpty());
        assertEquals(1, daily.leaveIntervals().size());
    }

    @Test
    void shouldReturnPartiallyAvailable_whenLeaveCoversPartOfSchedule() {

        prepareDistrictAdminAccess();
        prepareFacilityAndAssignmentAccess();

        DoctorSchedule schedule = createSchedule(
                "TUESDAY",
                LocalTime.of(9, 0),
                LocalTime.of(17, 0)
        );

        when(scheduleRepository.findAllByDoctorIdAndFacilityIdAndStatus(
                doctorId, facilityId, "ACTIVE"
        )).thenReturn(List.of(schedule));

        when(leaveRepository.findApprovedLeavesOverlappingDateRange(
                doctorId, facilityId, testDate, testDate
        )).thenReturn(List.of(
                createPartialDayLeave(
                        LocalTime.of(12, 0),
                        LocalTime.of(14, 0)
                )
        ));

        DoctorAvailabilityResponse response =
                availabilityService.getAvailability(
                        doctorId, facilityId, testDate, testDate
                );

        DailyAvailability daily = response.availability().get(0);

        assertEquals("PARTIALLY_AVAILABLE", daily.status());
        assertEquals(2, daily.availableIntervals().size());

        assertEquals(
                LocalTime.of(9, 0),
                daily.availableIntervals().get(0).startTime()
        );

        assertEquals(
                LocalTime.of(12, 0),
                daily.availableIntervals().get(0).endTime()
        );

        assertEquals(
                LocalTime.of(14, 0),
                daily.availableIntervals().get(1).startTime()
        );

        assertEquals(
                LocalTime.of(17, 0),
                daily.availableIntervals().get(1).endTime()
        );
    }

    @Test
    void shouldReturnUnavailable_whenPartialLeaveCoversEntireSchedule() {

        prepareDistrictAdminAccess();
        prepareFacilityAndAssignmentAccess();

        DoctorSchedule schedule = createSchedule(
                "TUESDAY",
                LocalTime.of(9, 0),
                LocalTime.of(13, 0)
        );

        when(scheduleRepository.findAllByDoctorIdAndFacilityIdAndStatus(
                doctorId, facilityId, "ACTIVE"
        )).thenReturn(List.of(schedule));

        when(leaveRepository.findApprovedLeavesOverlappingDateRange(
                doctorId, facilityId, testDate, testDate
        )).thenReturn(List.of(
                createPartialDayLeave(
                        LocalTime.of(9, 0),
                        LocalTime.of(13, 0)
                )
        ));

        DoctorAvailabilityResponse response =
                availabilityService.getAvailability(
                        doctorId, facilityId, testDate, testDate
                );

        assertEquals(
                "UNAVAILABLE",
                response.availability().get(0).status()
        );
    }

    @Test
    void shouldReturnAvailable_whenPartialLeaveIsOutsideSchedule() {

        prepareDistrictAdminAccess();
        prepareFacilityAndAssignmentAccess();

        DoctorSchedule schedule = createSchedule(
                "TUESDAY",
                LocalTime.of(9, 0),
                LocalTime.of(13, 0)
        );

        when(scheduleRepository.findAllByDoctorIdAndFacilityIdAndStatus(
                doctorId, facilityId, "ACTIVE"
        )).thenReturn(List.of(schedule));

        when(leaveRepository.findApprovedLeavesOverlappingDateRange(
                doctorId, facilityId, testDate, testDate
        )).thenReturn(List.of(
                createPartialDayLeave(
                        LocalTime.of(14, 0),
                        LocalTime.of(16, 0)
                )
        ));

        DoctorAvailabilityResponse response =
                availabilityService.getAvailability(
                        doctorId, facilityId, testDate, testDate
                );

        DailyAvailability daily = response.availability().get(0);

        assertEquals("AVAILABLE", daily.status());
        assertTrue(daily.leaveIntervals().isEmpty());
    }

    @Test
    void shouldReject_whenDateRangeExceeds31Days() {

        assertThrows(
                IllegalArgumentException.class,
                () -> availabilityService.getAvailability(
                        doctorId,
                        facilityId,
                        testDate,
                        testDate.plusDays(31)
                )
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldReject_whenEndDateIsBeforeStartDate() {

        assertThrows(
                IllegalArgumentException.class,
                () -> availabilityService.getAvailability(
                        doctorId,
                        facilityId,
                        testDate,
                        testDate.minusDays(1)
                )
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldReject_whenDoctorIsInactive() {

        prepareDistrictAdminAccess();

        doctor.changeStatus("INACTIVE");

        assertThrows(
                IllegalArgumentException.class,
                () -> availabilityService.getAvailability(
                        doctorId, facilityId, testDate, testDate
                )
        );

        verifyNoInteractions(facilityRepository);
        verifyNoInteractions(scheduleRepository);
    }

    @Test
    void shouldReject_whenDoctorHasNoActiveFacilityAssignment() {

        prepareDistrictAdminAccess();

        when(facilityRepository.existsById(facilityId))
                .thenReturn(true);

        when(assignmentRepository.findByDoctorIdAndFacilityId(
                doctorId, facilityId
        )).thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> availabilityService.getAvailability(
                        doctorId,
                        facilityId,
                        testDate,
                        testDate
                )
        );

        verifyNoInteractions(scheduleRepository);
    }
}
