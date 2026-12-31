
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.Designation;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;

import com.orchestriq.backend.repository.DesignationRepository;
import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicineDemandAnalysisAccessServiceTests {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private DesignationRepository designationRepository;

    @Mock
    private DoctorHospitalAssignmentRepository assignmentRepository;

    private MedicineDemandAnalysisAccessService accessService;

    private UUID userId;
    private UUID roleId;
    private UUID designationId;
    private UUID facilityId;

    @BeforeEach
    void setUp() {

        accessService = new MedicineDemandAnalysisAccessService(
                userRepository,
                roleRepository,
                designationRepository,
                assignmentRepository
        );

        userId = UUID.randomUUID();
        roleId = UUID.randomUUID();
        designationId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
    }

    private User mockUser(
            String status,
            UUID assignedFacilityId,
            UUID assignedDesignationId
    ) {

        User user = mock(User.class);

        lenient().when(user.getUserId()).thenReturn(userId);
        lenient().when(user.getRoleId()).thenReturn(roleId);
        lenient().when(user.getStatus()).thenReturn(status);
        lenient().when(user.getFacilityId()).thenReturn(assignedFacilityId);
        lenient().when(user.getDesignationId())
                .thenReturn(assignedDesignationId);

        return user;
    }

    private void prepareUser(User user, String roleName) {

        Role role = mock(Role.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(roleRepository.findById(roleId))
                .thenReturn(Optional.of(role));

        when(role.getRoleName()).thenReturn(roleName);
    }

    @Test
    void activeDistrictAdminCanAccessDistrictWideAnalysis() {

        User user = mockUser("ACTIVE", null, null);

        prepareUser(user, "DISTRICT_ADMIN");

        UUID result = accessService.requireDistrictAdmin(userId);

        assertEquals(userId, result);

        assertNull(
                accessService.requireDemandAnalysisViewer(userId)
        );
    }

    @Test
    void inactiveUserIsDeniedAccess() {

        User user = mockUser("INACTIVE", facilityId, null);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireActiveUser(userId)
        );
    }

    @Test
    void missingUserIsDeniedAccess() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireActiveUser(userId)
        );
    }

    @Test
    void activeHospitalAdminReceivesAssignedFacilityScope() {

        User user = mockUser("ACTIVE", facilityId, null);

        prepareUser(user, "HOSPITAL_ADMIN");

        UUID result =
                accessService.requireDemandAnalysisViewer(userId);

        assertEquals(facilityId, result);
    }

    @Test
    void hospitalAdminWithoutFacilityIsDeniedAccess() {

        User user = mockUser("ACTIVE", null, null);

        prepareUser(user, "HOSPITAL_ADMIN");

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireDemandAnalysisViewer(userId)
        );
    }

    @Test
    void activePharmacistReceivesAssignedFacilityScope() {

        User user = mockUser(
                "ACTIVE",
                facilityId,
                designationId
        );

        prepareUser(user, "HOSPITAL_STAFF");

        Designation designation = mock(Designation.class);

        when(designationRepository.findById(designationId))
                .thenReturn(Optional.of(designation));

        when(designation.getStatus()).thenReturn("ACTIVE");
        when(designation.getDesignationName()).thenReturn("Pharmacist");

        UUID result =
                accessService.requireDemandAnalysisViewer(userId);

        assertEquals(facilityId, result);
    }

    @Test
    void inactivePharmacistDesignationIsDeniedAccess() {

        User user = mockUser(
                "ACTIVE",
                facilityId,
                designationId
        );

        prepareUser(user, "HOSPITAL_STAFF");

        Designation designation = mock(Designation.class);

        when(designationRepository.findById(designationId))
                .thenReturn(Optional.of(designation));

        lenient().when(designation.getStatus()).thenReturn("INACTIVE");
        lenient().when(designation.getDesignationName()).thenReturn("Pharmacist");

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireDemandAnalysisViewer(userId)
        );
    }

    @Test
    void nonPharmacistHospitalStaffIsDeniedAccess() {

        User user = mockUser(
                "ACTIVE",
                facilityId,
                designationId
        );

        prepareUser(user, "HOSPITAL_STAFF");

        Designation designation = mock(Designation.class);

        when(designationRepository.findById(designationId))
                .thenReturn(Optional.of(designation));

        when(designation.getStatus()).thenReturn("ACTIVE");
        when(designation.getDesignationName()).thenReturn("Nurse");

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireDemandAnalysisViewer(userId)
        );
    }

    @Test
    void userWithUnrecognizedRoleIsDeniedAccess() {

        User user = mockUser("ACTIVE", facilityId, null);

        prepareUser(user, "UNKNOWN_ROLE");

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireDemandAnalysisViewer(userId)
        );
    }

    @Test
    void missingPharmacistDesignationIsDeniedAccess() {

        User user = mockUser("ACTIVE", facilityId, null);

        prepareUser(user, "HOSPITAL_STAFF");

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireDemandAnalysisViewer(userId)
        );
    }


    // =========================================================
    // PHASE 5 - ANALYTICS ACCESS TESTS
    // =========================================================

    @Test
    void activeDistrictAdminCanAccessDistrictWideAnalytics() {

        User user = mockUser("ACTIVE", null, null);

        prepareUser(user, "DISTRICT_ADMIN");

        UUID result =
                accessService.requireAnalyticsViewer(userId);

        assertNull(result);
    }

    @Test
    void activeHospitalAdminCanAccessAssignedFacilityAnalytics() {

        User user = mockUser("ACTIVE", facilityId, null);

        prepareUser(user, "HOSPITAL_ADMIN");

        UUID result =
                accessService.requireAnalyticsViewer(userId);

        assertEquals(facilityId, result);
    }

    @Test
    void activeHospitalStaffCanAccessAssignedFacilityAnalytics() {

        User user = mockUser("ACTIVE", facilityId, null);

        prepareUser(user, "HOSPITAL_STAFF");

        UUID result =
                accessService.requireAnalyticsViewer(userId);

        assertEquals(facilityId, result);
    }

    @Test
    void hospitalAdminWithoutFacilityCannotAccessAnalytics() {

        User user = mockUser("ACTIVE", null, null);

        prepareUser(user, "HOSPITAL_ADMIN");

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireAnalyticsViewer(userId)
        );
    }

    @Test
    void hospitalStaffWithoutFacilityCannotAccessAnalytics() {

        User user = mockUser("ACTIVE", null, null);

        prepareUser(user, "HOSPITAL_STAFF");

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireAnalyticsViewer(userId)
        );
    }

    @Test
    void inactiveUserCannotAccessAnalytics() {

        User user = mockUser("INACTIVE", facilityId, null);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireAnalyticsViewer(userId)
        );

        verifyNoInteractions(roleRepository);
    }

    @Test
    void doctorCannotAccessMedicineAnalytics() {

        User user = mockUser("ACTIVE", facilityId, null);

        prepareUser(user, "DOCTOR");

        assertThrows(
                AccessDeniedException.class,
                () -> accessService.requireAnalyticsViewer(userId)
        );
    }

}
