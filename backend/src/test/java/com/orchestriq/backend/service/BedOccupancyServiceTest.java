
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.Bed;
import com.orchestriq.backend.entity.BedOccupancyRecord;
import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.entity.Ward;

import com.orchestriq.backend.exception.ResourceConflictException;
import com.orchestriq.backend.exception.ResourceNotFoundException;

import com.orchestriq.backend.repository.BedOccupancyRecordRepository;
import com.orchestriq.backend.repository.BedRepository;
import com.orchestriq.backend.repository.DesignationRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BedOccupancyServiceTest {

    @Mock
    private BedOccupancyRecordRepository occupancyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private DesignationRepository designationRepository;

    @Mock
    private BedRepository bedRepository;

    @InjectMocks
    private BedOccupancyService occupancyService;

    private UUID userId;
    private UUID bedId;
    private UUID roleId;
    private UUID facilityId;

    private User user;
    private Role role;
    private Bed bed;
    private Ward ward;
    private HealthcareFacility facility;

    @BeforeEach
    void setUp() {

        userId = UUID.randomUUID();
        bedId = UUID.randomUUID();
        roleId = UUID.randomUUID();

        // Keep the facility ID separately.
        // Do not call another mocked method inside thenReturn().
        facilityId = UUID.fromString(
                "728ee669-efe3-4128-86a3-f72371b2fcec"
        );

        user = mock(User.class);
        role = mock(Role.class);
        bed = mock(Bed.class);
        ward = mock(Ward.class);
        facility = mock(HealthcareFacility.class);

        // User setup
        lenient().when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        lenient().when(user.getStatus())
                .thenReturn("ACTIVE");

        lenient().when(user.getRoleId())
                .thenReturn(roleId);

        lenient().when(user.getFacilityId())
                .thenReturn(facilityId);

        // Role setup
        lenient().when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        lenient().when(role.getRoleName())
                .thenReturn("HOSPITAL_ADMIN");

        // Bed setup
        lenient().when(bedRepository.findByBedIdForUpdate(bedId))
                .thenReturn(Optional.of(bed));

        lenient().when(bed.getWard())
                .thenReturn(ward);

        // Ward setup
        lenient().when(ward.getFacility())
                .thenReturn(facility);

        // Facility setup
        lenient().when(facility.getFacilityId())
                .thenReturn(facilityId);
    }

    // --------------------------------------------------
    // SUCCESSFUL OCCUPANCY
    // --------------------------------------------------

    @Test
    void shouldRecordBedOccupancySuccessfully() {

        when(bed.getStatus()).thenReturn("AVAILABLE");
        when(ward.getStatus()).thenReturn("ACTIVE");
        when(facility.getStatus()).thenReturn("ACTIVE");

        when(occupancyRepository
                .existsByBed_BedIdAndStatus(bedId, "ACTIVE"))
                .thenReturn(false);

        when(occupancyRepository.save(any(BedOccupancyRecord.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BedOccupancyRecord response =
                occupancyService.recordOccupancy(bedId, userId);

        assertNotNull(response);
        assertEquals("ACTIVE", response.getStatus());
        assertEquals(userId, response.getRecordedBy());
        assertEquals(bed, response.getBed());

        verify(occupancyRepository)
                .existsByBed_BedIdAndStatus(bedId, "ACTIVE");

        verify(occupancyRepository)
                .save(any(BedOccupancyRecord.class));
    }

    // --------------------------------------------------
    // ALREADY OCCUPIED BED
    // --------------------------------------------------

    @Test
    void shouldRejectOccupancyWhenBedIsAlreadyOccupied() {

        when(bed.getStatus()).thenReturn("AVAILABLE");
        when(ward.getStatus()).thenReturn("ACTIVE");
        when(facility.getStatus()).thenReturn("ACTIVE");

        when(occupancyRepository
                .existsByBed_BedIdAndStatus(bedId, "ACTIVE"))
                .thenReturn(true);

        assertThrows(
                ResourceConflictException.class,
                () -> occupancyService.recordOccupancy(bedId, userId)
        );

        verify(occupancyRepository, never())
                .save(any(BedOccupancyRecord.class));
    }

    // --------------------------------------------------
    // UNAVAILABLE BED
    // --------------------------------------------------

    @Test
    void shouldRejectOccupancyForUnavailableBed() {

        when(bed.getStatus()).thenReturn("OCCUPIED");

        assertThrows(
                ResourceConflictException.class,
                () -> occupancyService.recordOccupancy(bedId, userId)
        );

        verify(occupancyRepository, never())
                .save(any(BedOccupancyRecord.class));
    }

    // --------------------------------------------------
    // INACTIVE WARD
    // --------------------------------------------------

    @Test
    void shouldRejectOccupancyUnderInactiveWard() {

        when(bed.getStatus()).thenReturn("AVAILABLE");
        when(ward.getStatus()).thenReturn("INACTIVE");

        assertThrows(
                ResourceConflictException.class,
                () -> occupancyService.recordOccupancy(bedId, userId)
        );

        verify(occupancyRepository, never())
                .save(any(BedOccupancyRecord.class));
    }

    // --------------------------------------------------
    // INACTIVE USER
    // --------------------------------------------------

    @Test
    void shouldRejectOccupancyForInactiveUser() {

        when(user.getStatus()).thenReturn("INACTIVE");

        assertThrows(
                AccessDeniedException.class,
                () -> occupancyService.recordOccupancy(bedId, userId)
        );

        verify(bedRepository, never())
                .findByBedIdForUpdate(any(UUID.class));
    }

    // --------------------------------------------------
    // UNAUTHORIZED ROLE
    // --------------------------------------------------

    @Test
    void shouldRejectUnauthorizedRole() {

        when(role.getRoleName()).thenReturn("DOCTOR");

        assertThrows(
                AccessDeniedException.class,
                () -> occupancyService.recordOccupancy(bedId, userId)
        );

        verify(bedRepository, never())
                .findByBedIdForUpdate(any(UUID.class));
    }

    // --------------------------------------------------
    // BED OUTSIDE ASSIGNED FACILITY
    // --------------------------------------------------


    @Test
    void shouldRejectOccupancyForBedOutsideAssignedFacility() {

        // Simulate a facility different from the user's assigned facility.
        UUID differentFacilityId = UUID.randomUUID();

        when(facility.getFacilityId())
                .thenReturn(differentFacilityId);

        assertThrows(
                AccessDeniedException.class,
                () -> occupancyService.recordOccupancy(bedId, userId)
        );

        verify(occupancyRepository, never())
                .save(any(BedOccupancyRecord.class));
    }

    // --------------------------------------------------
    // BED DOES NOT EXIST
    // --------------------------------------------------

    @Test
    void shouldRejectOccupancyWhenBedDoesNotExist() {

        when(bedRepository.findByBedIdForUpdate(bedId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> occupancyService.recordOccupancy(bedId, userId)
        );
    }

    // --------------------------------------------------
    // RELEASE WITHOUT ACTIVE OCCUPANCY
    // --------------------------------------------------

    @Test
    void shouldRejectReleaseWhenNoActiveOccupancyExists() {

        when(occupancyRepository
                .findByBed_BedIdAndStatus(bedId, "ACTIVE"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceConflictException.class,
                () -> occupancyService.releaseOccupancy(bedId, userId)
        );

        verify(occupancyRepository, never())
                .save(any(BedOccupancyRecord.class));
    }

    // --------------------------------------------------
    // SUCCESSFUL OCCUPANCY RELEASE
    // --------------------------------------------------

    @Test
    void shouldReleaseActiveOccupancySuccessfully() {

        BedOccupancyRecord record =
                mock(BedOccupancyRecord.class);

        when(occupancyRepository
                .findByBed_BedIdAndStatus(bedId, "ACTIVE"))
                .thenReturn(Optional.of(record));

        when(occupancyRepository.save(record))
                .thenReturn(record);

        BedOccupancyRecord response =
                occupancyService.releaseOccupancy(bedId, userId);

        assertNotNull(response);

        verify(record).release(userId);

        verify(occupancyRepository).save(record);
    }
}
