package com.orchestriq.backend.service;

import com.orchestriq.backend.dto.MedicineStockShortageResponse;
import com.orchestriq.backend.entity.MedicineStockShortageOccurrence;
import com.orchestriq.backend.repository.MedicineStockShortageOccurrenceRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MedicineStockShortageQueryService {

    private final MedicineStockShortageOccurrenceRepository occurrenceRepository;
    private final MedicineDemandAnalysisAccessService accessService;

    public MedicineStockShortageQueryService(
            MedicineStockShortageOccurrenceRepository occurrenceRepository,
            MedicineDemandAnalysisAccessService accessService
    ) {
        this.occurrenceRepository = occurrenceRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<MedicineStockShortageResponse> getActive(UUID userId) {
        UUID facilityScope = accessService.requireDemandAnalysisViewer(userId);
        List<MedicineStockShortageOccurrence> rows = facilityScope == null
                ? occurrenceRepository.findByStatusOrderByFirstDetectedAtDesc(
                        MedicineStockShortageOccurrence.STATUS_ACTIVE)
                : occurrenceRepository.findByFacilityIdAndStatusOrderByFirstDetectedAtDesc(
                        facilityScope, MedicineStockShortageOccurrence.STATUS_ACTIVE);
        return rows.stream().map(MedicineStockShortageResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<MedicineStockShortageResponse> getFacility(
            UUID facilityId, UUID userId) {
        UUID facilityScope = accessService.requireDemandAnalysisViewer(userId);
        verifyFacilityScope(facilityId, facilityScope);
        return occurrenceRepository.findByFacilityIdAndStatusOrderByFirstDetectedAtDesc(
                        facilityId, MedicineStockShortageOccurrence.STATUS_ACTIVE)
                .stream().map(MedicineStockShortageResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<MedicineStockShortageResponse> getHistory(
            UUID requestedFacilityId, UUID userId) {
        UUID facilityScope = accessService.requireDemandAnalysisViewer(userId);
        if (facilityScope != null) {
            if (requestedFacilityId != null && !facilityScope.equals(requestedFacilityId)) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "You cannot view another facility's shortage history");
            }
            requestedFacilityId = facilityScope;
        }

        List<MedicineStockShortageOccurrence> rows = requestedFacilityId == null
                ? occurrenceRepository.findAllByOrderByFirstDetectedAtDesc()
                : occurrenceRepository.findByFacilityIdOrderByFirstDetectedAtDesc(requestedFacilityId);
        return rows.stream().map(MedicineStockShortageResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public MedicineStockShortageResponse getOne(UUID occurrenceId, UUID userId) {
        UUID facilityScope = accessService.requireDemandAnalysisViewer(userId);
        MedicineStockShortageOccurrence occurrence = occurrenceRepository.findById(occurrenceId)
                .orElseThrow(() -> new EntityNotFoundException("Medicine shortage occurrence not found"));
        verifyFacilityScope(occurrence.getFacilityId(), facilityScope);
        return MedicineStockShortageResponse.from(occurrence);
    }

    private void verifyFacilityScope(UUID requestedFacilityId, UUID facilityScope) {
        if (requestedFacilityId == null) {
            throw new IllegalArgumentException("Facility ID is required");
        }
        if (facilityScope != null && !facilityScope.equals(requestedFacilityId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You cannot access another facility's shortage information");
        }
    }
}
