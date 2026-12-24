
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.CreateDoctorRequest;
import com.orchestriq.backend.dto.DoctorResponse;

import com.orchestriq.backend.entity.Doctor;
import com.orchestriq.backend.entity.DoctorHospitalAssignment;
import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.entity.Designation;

import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;
import com.orchestriq.backend.repository.DoctorRepository;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;
import com.orchestriq.backend.repository.DesignationRepository;

import com.orchestriq.backend.security.PasswordHashService;

import com.orchestriq.backend.exception.DuplicateResourceException;
import com.orchestriq.backend.exception.ResourceNotFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import java.util.Comparator;

@Service
@Transactional
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final DoctorHospitalAssignmentRepository assignmentRepository;
    private final PasswordHashService passwordHashService;
    private final DesignationRepository designationRepository;

    public DoctorService(
            DoctorRepository doctorRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            HealthcareFacilityRepository facilityRepository,
            DoctorHospitalAssignmentRepository assignmentRepository,
            PasswordHashService passwordHashService,
            DesignationRepository designationRepository) {

        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.facilityRepository = facilityRepository;
        this.assignmentRepository = assignmentRepository;
        this.passwordHashService = passwordHashService;
        this.designationRepository = designationRepository;
    }

    // --------------------------------------------------
    // 1. REGISTER DOCTOR
    // --------------------------------------------------

    public DoctorResponse registerDoctor(CreateDoctorRequest request) {

        User creator = getAuthenticatedUser();

        String creatorRole = getRoleName(creator.getRoleId());

        // Only District Admin and Hospital Admin can register doctors
        if (!creatorRole.equals("DISTRICT_ADMIN")
                && !creatorRole.equals("HOSPITAL_ADMIN")) {

            throw new AccessDeniedException(
                    "You are not allowed to register doctors"
            );
        }

        // Hospital Admin must have an assigned facility
        HealthcareFacility hospital = null;

        if (creatorRole.equals("HOSPITAL_ADMIN")) {

            if (creator.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital Admin is not assigned to a healthcare facility"
                );
            }

            hospital = facilityRepository.findById(creator.getFacilityId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Healthcare facility not found"
                            )
                    );

            if (!"ACTIVE".equalsIgnoreCase(hospital.getStatus())) {
                throw new IllegalArgumentException(
                        "Cannot register doctors for an inactive healthcare facility"
                );
            }
        }

        // Normalize request values
        String email = normalizeEmail(request.email());

        String doctorCode = request.doctorCode()
                .trim()
                .toUpperCase(Locale.ROOT);

        String registrationNumber = request.medicalRegistrationNumber()
                .trim()
                .toUpperCase(Locale.ROOT);

        String registrationAuthority = request.registrationAuthority()
                .trim()
                .toUpperCase(Locale.ROOT);

        String gender = request.gender()
                .trim()
                .toUpperCase(Locale.ROOT);

        // Validate gender
        if (!Set.of("MALE", "FEMALE", "OTHER").contains(gender)) {
            throw new IllegalArgumentException(
                    "Gender must be MALE, FEMALE or OTHER"
            );
        }

        // Check duplicate email
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException(
                    "A user with this email already exists"
            );
        }

        // Check duplicate doctor code
        if (doctorRepository.existsByDoctorCodeIgnoreCase(doctorCode)) {
            throw new DuplicateResourceException(
                    "A doctor with this doctor code already exists"
            );
        }

        // Check duplicate medical registration
        if (doctorRepository
                .existsByMedicalRegistrationNumberIgnoreCaseAndRegistrationAuthorityIgnoreCase(
                        registrationNumber,
                        registrationAuthority
                )) {

            throw new DuplicateResourceException(
                    "A doctor with this medical registration number and authority already exists"
            );
        }

        // --------------------------------------------------
        // VALIDATE DOCTOR DESIGNATION
        // --------------------------------------------------

        Designation designation = designationRepository.findById(
                        request.designationId()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Designation not found"
                        )
                );

        if (!"ACTIVE".equalsIgnoreCase(designation.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot assign an inactive designation to a doctor"
            );
        }

        // --------------------------------------------------
        // GET DOCTOR ROLE
        // --------------------------------------------------

        Role doctorRole = roleRepository.findByRoleNameIgnoreCase("DOCTOR")
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "DOCTOR role not found. Please configure the role first."
                        )
                );

        // Hash password using BCrypt
        String passwordHash =
                passwordHashService.hashPassword(request.password());

        // --------------------------------------------------
        // CREATE DOCTOR USER ACCOUNT
        // --------------------------------------------------

        // Facility ID remains null because doctors can work at multiple hospitals.
        // Designation ID is assigned to the doctor user account.

        User doctorUser = User.create(
                request.fullName().trim(),
                email,
                passwordHash,
                doctorRole.getRoleId(),
                designation.getDesignationId(),
                null,
                creator.getUserId()
        );

        User savedUser = userRepository.save(doctorUser);

        // --------------------------------------------------
        // CREATE DOCTOR MASTER RECORD
        // --------------------------------------------------

        Doctor doctor = Doctor.create(
                savedUser.getUserId(),
                doctorCode,
                registrationNumber,
                registrationAuthority,
                gender,
                request.dateOfBirth()
        );

        Doctor savedDoctor = doctorRepository.save(doctor);

        // --------------------------------------------------
        // AUTOMATIC HOSPITAL ASSIGNMENT
        // --------------------------------------------------

        if (hospital != null) {

            DoctorHospitalAssignment assignment =
                    DoctorHospitalAssignment.create(
                            savedDoctor.getDoctorId(),
                            hospital.getFacilityId(),
                            creator.getUserId()
                    );

            assignmentRepository.save(assignment);
        }

        // Return doctor details with designation
        return DoctorResponse.from(
                savedDoctor,
                savedUser.getFullName(),
                savedUser.getEmail(),
                designation.getDesignationId(),
                designation.getDesignationName()
        );
    }

    // --------------------------------------------------
    // 2. GET ALL DOCTORS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DoctorResponse> getAllDoctors() {

        User requester = getAuthenticatedUser();

        String requesterRole = getRoleName(requester.getRoleId());

        List<Doctor> doctors;

        // DISTRICT_ADMIN can view all doctors
        if (requesterRole.equals("DISTRICT_ADMIN")) {

            doctors = doctorRepository.findAll();

        }

        // HOSPITAL_ADMIN can view doctors assigned to their hospital
        else if (requesterRole.equals("HOSPITAL_ADMIN")) {

            if (requester.getFacilityId() == null) {
                throw new AccessDeniedException(
                        "Hospital Admin is not assigned to a healthcare facility"
                );
            }

            var assignments =
                    assignmentRepository.findAllByFacilityIdAndStatus(
                            requester.getFacilityId(),
                            "ACTIVE"
                    );

            List<UUID> doctorIds = assignments.stream()
                    .map(assignment -> assignment.getDoctorId())
                    .toList();

            doctors = doctorRepository.findAllById(doctorIds);

        } else {

            throw new AccessDeniedException(
                    "You are not allowed to view doctors"
            );
        }

        // Convert Doctor entities into response DTOs
        return doctors.stream()
                .sorted(
                        Comparator.comparing(Doctor::getCreatedAt).reversed()
                )
                .map(this::toDoctorResponse)
                .toList();
    }

    // --------------------------------------------------
    // 3. CONVERT DOCTOR ENTITY TO RESPONSE DTO
    // --------------------------------------------------

    private DoctorResponse toDoctorResponse(Doctor doctor) {

        User doctorUser = userRepository.findById(doctor.getUserId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Doctor user account not found: "
                                        + doctor.getUserId()
                        )
                );

        Designation designation = designationRepository.findById(
                        doctorUser.getDesignationId()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Doctor designation not found"
                        )
                );

        return DoctorResponse.from(
                doctor,
                doctorUser.getFullName(),
                doctorUser.getEmail(),
                designation.getDesignationId(),
                designation.getDesignationName()
        );
    }

    // --------------------------------------------------
    // COMMON HELPER METHODS
    // --------------------------------------------------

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
                                "Authenticated user not found: " + userId
                        )
                );
    }

    private String getRoleName(UUID roleId) {

        return roleRepository.findById(roleId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Role not found: " + roleId
                        )
                )
                .getRoleName()
                .toUpperCase(Locale.ROOT);
    }

    private String normalizeEmail(String email) {

        return email.trim().toLowerCase(Locale.ROOT);
    }
}
