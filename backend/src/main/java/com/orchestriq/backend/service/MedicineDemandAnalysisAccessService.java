
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.Designation;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.repository.DesignationRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;

@Service
public class MedicineDemandAnalysisAccessService {

    private static final String ROLE_DISTRICT_ADMIN = "DISTRICT_ADMIN";
    private static final String ROLE_HOSPITAL_ADMIN = "HOSPITAL_ADMIN";
    private static final String ROLE_HOSPITAL_STAFF = "HOSPITAL_STAFF";
    private static final String ROLE_DOCTOR = "DOCTOR";
    private final DoctorHospitalAssignmentRepository assignmentRepository;

    private static final String DESIGNATION_PHARMACIST = "Pharmacist";

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DesignationRepository designationRepository;

    public MedicineDemandAnalysisAccessService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            DesignationRepository designationRepository,
            DoctorHospitalAssignmentRepository assignmentRepository
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.designationRepository = designationRepository;
        this.assignmentRepository = assignmentRepository;
    }

    @Transactional(readOnly = true)
    public User requireActiveUser(UUID userId) {

        if (userId == null) {
            throw new AccessDeniedException(
                    "Authenticated user is required."
            );
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException(
                        "User account was not found."
                ));

        if (!STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "Inactive users cannot access demand analysis."
            );
        }

        return user;
    }

    @Transactional(readOnly = true)
    public UUID requireDistrictAdmin(UUID userId) {

        User user = requireActiveUser(userId);

        String role = getRoleName(user);

        if (!ROLE_DISTRICT_ADMIN.equalsIgnoreCase(role)) {
            throw new AccessDeniedException(
                    "Only District Admin can perform this operation."
            );
        }

        return user.getUserId();
    }

    @Transactional(readOnly = true)
    public UUID requireHospitalAdmin(UUID userId) {

        User user = requireActiveUser(userId);

        String role = getRoleName(user);

        if (!ROLE_HOSPITAL_ADMIN.equalsIgnoreCase(role)) {
            throw new AccessDeniedException(
                    "Only Hospital Admin can perform this operation."
            );
        }

        if (user.getFacilityId() == null) {
            throw new AccessDeniedException(
                    "Hospital Admin has no assigned facility."
            );
        }

        return user.getFacilityId();
    }

    @Transactional(readOnly = true)
    public UUID requireDoctorFacility(UUID userId, UUID facilityId) {

        User user = requireActiveUser(userId);

        if (!ROLE_DOCTOR.equals(getRoleName(user))) {
            throw new AccessDeniedException(
                    "Only doctors can access medicine availability."
            );
        }

        if (facilityId == null) {
            throw new AccessDeniedException(
                    "A hospital facility must be selected."
            );
        }

        List<UUID> assignedFacilityIds =
                assignmentRepository.findActiveFacilityIdsByUserId(userId);

        if (!assignedFacilityIds.contains(facilityId)) {
            throw new AccessDeniedException(
                    "You do not have an active assignment to this facility."
            );
        }

        return facilityId;
    }

    @Transactional(readOnly = true)
    public UUID requireDemandAnalysisViewer(UUID userId) {

        User user = requireActiveUser(userId);

        String role = getRoleName(user);

        if (ROLE_DISTRICT_ADMIN.equalsIgnoreCase(role)) {
            return null;
        }

        if (ROLE_HOSPITAL_ADMIN.equalsIgnoreCase(role)) {

            if (user.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital Admin has no assigned facility."
                );
            }

            return user.getFacilityId();
        }

        if (ROLE_HOSPITAL_STAFF.equalsIgnoreCase(role)) {

            Designation designation = getDesignation(user);

            if (!STATUS_ACTIVE.equalsIgnoreCase(
                    designation.getStatus()
            ) || !DESIGNATION_PHARMACIST.equalsIgnoreCase(
                    designation.getDesignationName()
            )) {
                throw new AccessDeniedException(
                        "Only authorized medicine department staff "
                                + "can view demand analysis."
                );
            }

            if (user.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital staff has no assigned facility."
                );
            }

            return user.getFacilityId();
        }

        throw new AccessDeniedException(
                "You are not authorized to view demand analysis."
        );
    }

    @Transactional(readOnly = true)
    public UUID requireDoctor(UUID userId) {

        User user = requireActiveUser(userId);

        String role = getRoleName(user);

        if (!ROLE_DOCTOR.equalsIgnoreCase(role)) {
            throw new AccessDeniedException(
                    "Only doctors can access medicine availability."
            );
        }

        if (user.getFacilityId() == null) {
            throw new AccessDeniedException(
                    "Doctor has no assigned facility. "
                            + "Please contact the administrator."
            );
        }

        return user.getFacilityId();
    }

    private String getRoleName(User user) {

        Role role = roleRepository.findById(user.getRoleId())
                .orElseThrow(() -> new AccessDeniedException(
                        "User role was not found."
                ));

        return role.getRoleName();
    }

    private Designation getDesignation(User user) {

        if (user.getDesignationId() == null) {
            throw new AccessDeniedException(
                    "User designation is not configured."
            );
        }

        return designationRepository.findById(user.getDesignationId())
                .orElseThrow(() -> new AccessDeniedException(
                        "User designation was not found."
                ));
    }

    @Transactional(readOnly = true)
    public UUID requireAnalyticsViewer(UUID userId) {

        User user = requireActiveUser(userId);

        String role = getRoleName(user);

        if (ROLE_DISTRICT_ADMIN.equalsIgnoreCase(role)) {
            return null;
        }

        if (ROLE_HOSPITAL_ADMIN.equalsIgnoreCase(role)) {

            if (user.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital Admin has no assigned facility."
                );
            }

            return user.getFacilityId();
        }

        if (ROLE_HOSPITAL_STAFF.equalsIgnoreCase(role)) {

            if (user.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital Staff has no assigned facility."
                );
            }

            return user.getFacilityId();
        }

        throw new AccessDeniedException(
                "You are not authorized to view medicine analytics."
        );
    }
}
