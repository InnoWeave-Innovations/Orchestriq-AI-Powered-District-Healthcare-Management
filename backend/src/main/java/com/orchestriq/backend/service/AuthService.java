
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.LoginRequest;
import com.orchestriq.backend.dto.LoginResponse;
import com.orchestriq.backend.entity.Role;
import com.orchestriq.backend.entity.User;
import com.orchestriq.backend.repository.RoleRepository;
import com.orchestriq.backend.repository.UserRepository;
import com.orchestriq.backend.security.JwtService;
import com.orchestriq.backend.security.PasswordHashService;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.orchestriq.backend.dto.UserContextResponse;
import com.orchestriq.backend.dto.FacilitySummary;
import com.orchestriq.backend.entity.Designation;
import com.orchestriq.backend.entity.HealthcareFacility;
import com.orchestriq.backend.entity.Doctor;
import com.orchestriq.backend.repository.DesignationRepository;
import com.orchestriq.backend.repository.HealthcareFacilityRepository;
import com.orchestriq.backend.repository.DoctorRepository;
import com.orchestriq.backend.repository.DoctorHospitalAssignmentRepository;

import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordHashService passwordHashService;
    private final JwtService jwtService;
    private final DesignationRepository designationRepository;
    private final HealthcareFacilityRepository facilityRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorHospitalAssignmentRepository assignmentRepository;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordHashService passwordHashService,
            JwtService jwtService,
            DesignationRepository designationRepository,
            HealthcareFacilityRepository facilityRepository,
            DoctorRepository doctorRepository,
            DoctorHospitalAssignmentRepository assignmentRepository) {

        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordHashService = passwordHashService;
        this.jwtService = jwtService;
        this.designationRepository = designationRepository;
        this.facilityRepository = facilityRepository;
        this.doctorRepository = doctorRepository;
        this.assignmentRepository = assignmentRepository;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {

        User user = userRepository
                .findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password"
                ));

        if (!passwordHashService.matches(
                request.password(),
                user.getPasswordHash())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Account is not active"
            );
        }

        // Upgrade legacy SHA-512 password hashes to BCrypt
        if (passwordHashService.needsRehash(user.getPasswordHash())) {

            user.changePasswordHash(
                    passwordHashService.hashPassword(request.password())
            );

            userRepository.save(user);
        }

        Role role = roleRepository.findById(user.getRoleId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "User role configuration is invalid"
                ));

        String token = jwtService.generateToken(
                user.getUserId(),
                role.getRoleName()
        );

        return new LoginResponse(
                token,
                "Bearer",
                900,
                user.getUserId(),
                user.getFullName(),
                role.getRoleName()
        );
    }


    @Transactional(readOnly = true)
    public UserContextResponse getCurrentUserContext(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Authenticated user not found"
                ));

        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Account is not active"
            );
        }

        Role role = roleRepository.findById(user.getRoleId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "User role configuration is invalid"
                ));

        String roleName = role.getRoleName();

        String designationName = null;

        if (user.getDesignationId() != null) {
            Designation designation = designationRepository
                    .findById(user.getDesignationId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.INTERNAL_SERVER_ERROR,
                            "User designation configuration is invalid"
                    ));

            designationName = designation.getDesignationName();
        }

        UUID facilityId = null;
        String facilityName = null;
        List<FacilitySummary> facilities = List.of();

        if ("DOCTOR".equalsIgnoreCase(roleName)) {

            Doctor doctor = doctorRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Doctor profile is not configured"
                    ));

            if (!"ACTIVE".equals(doctor.getStatus())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Doctor profile is not active"
                );
            }

            List<UUID> facilityIds =
                    assignmentRepository.findActiveFacilityIdsByUserId(userId);

            facilities = facilityRepository.findAllById(facilityIds)
                    .stream()
                    .map(facility -> new FacilitySummary(
                            facility.getFacilityId(),
                            facility.getFacilityName()
                    ))
                    .toList();

            if (facilities.size() == 1) {
                facilityId = facilities.get(0).facilityId();
                facilityName = facilities.get(0).facilityName();
            }

        } else if (!"DISTRICT_ADMIN".equalsIgnoreCase(roleName)
                && user.getFacilityId() != null) {

            HealthcareFacility facility = facilityRepository
                    .findById(user.getFacilityId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.INTERNAL_SERVER_ERROR,
                            "User facility configuration is invalid"
                    ));

            facilityId = facility.getFacilityId();
            facilityName = facility.getFacilityName();

            facilities = List.of(
                    new FacilitySummary(facilityId, facilityName)
            );
        }

        return new UserContextResponse(
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                roleName,
                user.getRoleId(),
                user.getDesignationId(),
                designationName,
                facilityId,
                facilityName,
                facilities
        );
    }

}
