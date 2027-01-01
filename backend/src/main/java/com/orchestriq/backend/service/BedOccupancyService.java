
package com.orchestriq.backend.service;

import com.orchestriq.backend.entity.Bed;
import com.orchestriq.backend.entity.BedOccupancyRecord;
import com.orchestriq.backend.entity.Designation;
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

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class BedOccupancyService {

    private final BedOccupancyRecordRepository occupancyRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DesignationRepository designationRepository;
    private final BedRepository bedRepository;

    public BedOccupancyService(
            BedOccupancyRecordRepository occupancyRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            DesignationRepository designationRepository,
            BedRepository bedRepository
    ) {
        this.occupancyRepository = occupancyRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.designationRepository = designationRepository;
        this.bedRepository = bedRepository;
    }

    // 1. RECORD BED OCCUPANCY

    public BedOccupancyRecord recordOccupancy(
            UUID bedId,
            UUID userId
    ) {

        User user = getActiveUser(userId);

        String role = getUserRole(user);

        String designation = null;

        if ("HOSPITAL_STAFF".equals(role)) {
            designation = getUserDesignation(user);
        }

        validateOccupancyPermission(role, designation);

        // Lock the bed row to prevent concurrent occupancy operations.

        Bed bed = bedRepository.findByBedIdForUpdate(bedId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Bed not found")
                );

        UUID facilityId =
                bed.getWard().getFacility().getFacilityId();

        validateFacilityAccess(facilityId, user, role);

        // Only available beds can be occupied.

        if (!"AVAILABLE".equalsIgnoreCase(bed.getStatus())) {
            throw new ResourceConflictException(
                    "Only available beds can be occupied"
            );
        }

        Ward ward = bed.getWard();

        if (!"ACTIVE".equalsIgnoreCase(ward.getStatus())) {
            throw new ResourceConflictException(
                    "Cannot occupy a bed under an inactive ward"
            );
        }

        HealthcareFacility facility = ward.getFacility();

        if (!"ACTIVE".equalsIgnoreCase(facility.getStatus())) {
            throw new ResourceConflictException(
                    "Cannot occupy a bed under an inactive facility"
            );
        }

        // Check whether an active occupancy already exists.

        boolean alreadyOccupied =
                occupancyRepository.existsByBed_BedIdAndStatus(
                        bedId,
                        "ACTIVE"
                );

        if (alreadyOccupied) {
            throw new ResourceConflictException(
                    "This bed is already occupied"
            );
        }

        BedOccupancyRecord record =
                BedOccupancyRecord.create(bed, userId);

        bed.changeStatus("OCCUPIED");

        return occupancyRepository.save(record);
    }

    // 2. RELEASE BED OCCUPANCY

    public BedOccupancyRecord releaseOccupancy(
            UUID bedId,
            UUID userId
    ) {

        User user = getActiveUser(userId);

        String role = getUserRole(user);

        String designation = null;

        if ("HOSPITAL_STAFF".equals(role)) {
            designation = getUserDesignation(user);
        }

        validateOccupancyPermission(role, designation);

        // Lock the bed before releasing its occupancy.

        Bed bed = bedRepository.findByBedIdForUpdate(bedId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Bed not found")
                );

        UUID facilityId =
                bed.getWard().getFacility().getFacilityId();

        validateFacilityAccess(facilityId, user, role);

        // Find the active occupancy record.

        BedOccupancyRecord record =
                occupancyRepository.findByBed_BedIdAndStatus(
                        bedId,
                        "ACTIVE"
                ).orElseThrow(() ->
                        new ResourceConflictException(
                                "This bed does not have an active occupancy record"
                        )
                );

        // Close the active occupancy period.

        // Close the active occupancy period.
        record.release(userId);

        bed.changeStatus("AVAILABLE");

        return occupancyRepository.save(record);
    }

    // 3. VALIDATE OCCUPANCY PERMISSION

    private void validateOccupancyPermission(
            String role,
            String designation
    ) {

        if ("DISTRICT_ADMIN".equals(role)
                || "HOSPITAL_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_STAFF".equals(role)
                && ("WARD ASSISTANT".equals(designation)
                || "STAFF NURSE".equals(designation))) {
            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to manage bed occupancy"
        );
    }

    // 4. VALIDATE FACILITY ACCESS

    private void validateFacilityAccess(
            UUID facilityId,
            User user,
            String role
    ) {

        if ("DISTRICT_ADMIN".equals(role)) {
            return;
        }

        if ("HOSPITAL_ADMIN".equals(role)
                || "HOSPITAL_STAFF".equals(role)) {

            if (user.getFacilityId() == null
                    || !facilityId.equals(user.getFacilityId())) {

                throw new AccessDeniedException(
                        "You are not authorized to access this facility"
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "You are not authorized to access this facility"
        );
    }

    // 5. GET ACTIVE USER

    private User getActiveUser(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"
                        )
                );

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AccessDeniedException(
                    "User account is not active"
            );
        }

        return user;
    }

    // 6. GET USER ROLE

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

    // 7. GET USER DESIGNATION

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

        if (!"ACTIVE".equalsIgnoreCase(designation.getStatus())) {
            throw new AccessDeniedException(
                    "User designation is not active"
            );
        }

        return designation.getDesignationName()
                .trim()
                .toUpperCase(Locale.ROOT);
    }
}
