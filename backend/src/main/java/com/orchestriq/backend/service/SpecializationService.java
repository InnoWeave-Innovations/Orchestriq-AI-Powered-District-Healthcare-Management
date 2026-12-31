
package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.SpecializationRequest;
import com.orchestriq.backend.dto.SpecializationResponse;
import com.orchestriq.backend.entity.Specialization;
import com.orchestriq.backend.exception.DuplicateResourceException;
import com.orchestriq.backend.exception.ResourceNotFoundException;
import com.orchestriq.backend.repository.SpecializationRepository;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class SpecializationService {

    private static final String NAME_CONSTRAINT =
            "uq_specializations_name_ci";

    private final SpecializationRepository specializationRepository;

    public SpecializationService(
            SpecializationRepository specializationRepository
    ) {
        this.specializationRepository = specializationRepository;
    }

    // --------------------------------------------------
    // 1. CREATE SPECIALIZATION
    // --------------------------------------------------

    public SpecializationResponse createSpecialization(
            SpecializationRequest request
    ) {

        String name = normalizeName(request.specializationName());

        if (specializationRepository.existsByNormalizedName(name)) {
            throw new DuplicateResourceException(
                    "Specialization name already exists"
            );
        }

        Specialization specialization = Specialization.create(
                name,
                normalizeDescription(request.description())
        );

        try {

            Specialization saved =
                    specializationRepository.saveAndFlush(specialization);

            return SpecializationResponse.from(saved);

        } catch (DataIntegrityViolationException exception) {

            if (isNameConstraintViolation(exception)) {
                throw new DuplicateResourceException(
                        "Specialization name already exists"
                );
            }

            throw exception;
        }
    }

    // --------------------------------------------------
    // 2. GET ALL SPECIALIZATIONS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<SpecializationResponse> getAllSpecializations() {

        return specializationRepository.findAll()
                .stream()
                .map(SpecializationResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 3. GET SPECIALIZATION BY ID
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public SpecializationResponse getSpecializationById(UUID id) {

        Specialization specialization = specializationRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Specialization not found"
                        )
                );

        return SpecializationResponse.from(specialization);
    }

    // --------------------------------------------------
    // 4. SEARCH SPECIALIZATIONS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<SpecializationResponse> searchSpecializations(
            String keyword
    ) {

        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException(
                    "Search keyword is required"
            );
        }

        return specializationRepository
                .findAllBySpecializationNameContainingIgnoreCase(
                        keyword.trim()
                )
                .stream()
                .map(SpecializationResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 5. FILTER BY STATUS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<SpecializationResponse> getSpecializationsByStatus(
            String status
    ) {

        String normalizedStatus = normalizeStatus(status);

        return specializationRepository
                .findAllByStatus(normalizedStatus)
                .stream()
                .map(SpecializationResponse::from)
                .toList();
    }

    // --------------------------------------------------
    // 6. UPDATE SPECIALIZATION
    // --------------------------------------------------

    public SpecializationResponse updateSpecialization(
            UUID id,
            SpecializationRequest request
    ) {

        Specialization specialization = specializationRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Specialization not found"
                        )
                );

        String name = normalizeName(request.specializationName());

        boolean duplicate =
                specializationRepository.existsByNormalizedName(name);

        boolean sameName = name.equalsIgnoreCase(
                normalizeName(specialization.getSpecializationName())
        );

        if (duplicate && !sameName) {
            throw new DuplicateResourceException(
                    "Specialization name already exists"
            );
        }

        specialization.updateDetails(
                name,
                normalizeDescription(request.description())
        );

        try {

            Specialization updated =
                    specializationRepository.saveAndFlush(specialization);

            return SpecializationResponse.from(updated);

        } catch (DataIntegrityViolationException exception) {

            if (isNameConstraintViolation(exception)) {
                throw new DuplicateResourceException(
                        "Specialization name already exists"
                );
            }

            throw exception;
        }
    }

    // --------------------------------------------------
    // 7. CHANGE SPECIALIZATION STATUS
    // --------------------------------------------------

    public SpecializationResponse changeSpecializationStatus(
            UUID id,
            String status
    ) {

        Specialization specialization = specializationRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Specialization not found"
                        )
                );

        String normalizedStatus = normalizeStatus(status);

        specialization.changeStatus(normalizedStatus);

        return SpecializationResponse.from(
                specializationRepository.saveAndFlush(specialization)
        );
    }

    // --------------------------------------------------
    // DATABASE CONSTRAINT HANDLING
    // --------------------------------------------------

    private boolean isNameConstraintViolation(Throwable exception) {

        Throwable current = exception;

        while (current != null) {

            if (current instanceof ConstraintViolationException violation) {

                return NAME_CONSTRAINT.equalsIgnoreCase(
                        violation.getConstraintName()
                );
            }

            current = current.getCause();
        }

        return false;
    }

    // --------------------------------------------------
    // COMMON NORMALIZATION METHODS
    // --------------------------------------------------

    private String normalizeName(String name) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Specialization name is required"
            );
        }

        return name.trim();
    }

    private String normalizeDescription(String description) {

        if (description == null || description.isBlank()) {
            return null;
        }

        return description.trim();
    }

    private String normalizeStatus(String status) {

        if (status == null) {
            throw new IllegalArgumentException(
                    "Status is required"
            );
        }

        String normalized = status.trim().toUpperCase(Locale.ROOT);

        if (!"ACTIVE".equals(normalized)
                && !"INACTIVE".equals(normalized)) {

            throw new IllegalArgumentException(
                    "Status must be ACTIVE or INACTIVE"
            );
        }

        return normalized;
    }
}
