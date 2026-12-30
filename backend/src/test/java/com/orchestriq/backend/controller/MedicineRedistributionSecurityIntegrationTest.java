
package com.orchestriq.backend.controller;

import com.orchestriq.backend.entity.MedicineRedistributionRun;
import com.orchestriq.backend.security.JwtService;
import com.orchestriq.backend.security.TokenRevocationService;
import com.orchestriq.backend.service.MedicineDemandAnalysisAccessService;
import com.orchestriq.backend.service.MedicineRedistributionService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.orchestriq.backend.entity.MedicineRedistributionRecommendation;
import com.orchestriq.backend.repository.MedicineRedistributionRunRepository;
import com.orchestriq.backend.repository.MedicineRedistributionRecommendationRepository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;

@SpringBootTest
@AutoConfigureMockMvc
class MedicineRedistributionSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private TokenRevocationService tokenRevocationService;

    @MockitoBean
    private MedicineRedistributionService redistributionService;

    @MockitoBean
    private MedicineDemandAnalysisAccessService accessService;

    @MockitoBean
    private MedicineRedistributionRunRepository runRepository;

    @MockitoBean
    private MedicineRedistributionRecommendationRepository
            recommendationRepository;

    private UUID districtAdminId;
    private UUID hospitalAdminId;
    private UUID demandRunId;
    private UUID redistributionRunId;
    private UUID facilityId;

    private MedicineRedistributionRun mockSuccessfulRun(UUID runId) {

        MedicineRedistributionRun run =
                mock(MedicineRedistributionRun.class);

        when(run.getRedistributionRunId()).thenReturn(runId);
        when(run.getDemandAnalysisRunId()).thenReturn(demandRunId);
        when(run.getStatus()).thenReturn(
                MedicineRedistributionRun.STATUS_SUCCESS
        );
        when(run.getRecommendationCount()).thenReturn(1);

        return run;
    }

    @BeforeEach
    void setUp() {

        districtAdminId = UUID.randomUUID();
        hospitalAdminId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
        demandRunId = UUID.randomUUID();
        redistributionRunId = UUID.randomUUID();

        when(tokenRevocationService.isRevoked(any(String.class)))
                .thenReturn(false);
    }

    private String generateToken(UUID userId, String role) {
        return jwtService.generateToken(userId, role);
    }

    @Test
    void requestWithoutJwtTokenReturns401() throws Exception {

        mockMvc.perform(
                        post("/api/v1/redistribution/runs/{demandRunId}",
                                demandRunId)
                )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(redistributionService);
    }

    @Test
    void requestWithInvalidJwtTokenReturns401() throws Exception {

        mockMvc.perform(
                        post("/api/v1/redistribution/runs/{demandRunId}",
                                demandRunId)
                                .header(
                                        "Authorization",
                                        "Bearer invalid.jwt.token"
                                )
                )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(redistributionService);
    }

    @Test
    void validDistrictAdminJwtCanGenerateRecommendations()
            throws Exception {

        String token = generateToken(
                districtAdminId,
                "DISTRICT_ADMIN"
        );

        MedicineRedistributionRun run =
                mock(MedicineRedistributionRun.class);

        when(run.getRedistributionRunId())
                .thenReturn(redistributionRunId);

        when(run.getDemandAnalysisRunId())
                .thenReturn(demandRunId);

        when(run.getStatus())
                .thenReturn(MedicineRedistributionRun.STATUS_SUCCESS);

        when(run.getRecommendationCount())
                .thenReturn(0);

        when(accessService.requireDistrictAdmin(districtAdminId))
                .thenReturn(districtAdminId);

        when(redistributionService.generateRecommendations(demandRunId))
                .thenReturn(run);

        mockMvc.perform(
                        post("/api/v1/redistribution/runs/{demandRunId}",
                                demandRunId)
                                .header(
                                        "Authorization",
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.redistributionRunId")
                        .value(redistributionRunId.toString()))
                .andExpect(jsonPath("$.demandAnalysisRunId")
                        .value(demandRunId.toString()))
                .andExpect(jsonPath("$.status")
                        .value(MedicineRedistributionRun.STATUS_SUCCESS));

        verify(accessService).requireDistrictAdmin(districtAdminId);

        verify(redistributionService)
                .generateRecommendations(demandRunId);
    }

    @Test
    void hospitalAdminCannotGenerateRecommendations()
            throws Exception {

        String token = generateToken(
                hospitalAdminId,
                "HOSPITAL_ADMIN"
        );

        when(accessService.requireDistrictAdmin(hospitalAdminId))
                .thenThrow(new AccessDeniedException(
                        "Only District Admin can perform this operation."
                ));

        mockMvc.perform(
                        post("/api/v1/redistribution/runs/{demandRunId}",
                                demandRunId)
                                .header(
                                        "Authorization",
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isForbidden());

        verify(redistributionService, never())
                .generateRecommendations(any(UUID.class));
    }

    @Test
    void revokedJwtTokenReturns401() throws Exception {

        String token = generateToken(
                districtAdminId,
                "DISTRICT_ADMIN"
        );

        when(tokenRevocationService.isRevoked(any(String.class)))
                .thenReturn(true);

        mockMvc.perform(
                        post("/api/v1/redistribution/runs/{demandRunId}",
                                demandRunId)
                                .header(
                                        "Authorization",
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(redistributionService);
    }

    @Test
    void districtAdminCanRetrieveAllRedistributionRuns()
            throws Exception {

        String token = generateToken(
                districtAdminId,
                "DISTRICT_ADMIN"
        );

        MedicineRedistributionRun run =
                mockSuccessfulRun(redistributionRunId);

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt")
        )).thenReturn(List.of(run));

        mockMvc.perform(
                        get("/api/v1/redistribution/runs")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].redistributionRunId")
                        .value(redistributionRunId.toString()))
                .andExpect(jsonPath("$[0].status")
                        .value(MedicineRedistributionRun.STATUS_SUCCESS));

        verify(accessService)
                .requireDemandAnalysisViewer(districtAdminId);
    }

    @Test
    void hospitalAdminCanOnlyRetrieveRunsInvolvingTheirFacility()
            throws Exception {

        String token = generateToken(
                hospitalAdminId,
                "HOSPITAL_ADMIN"
        );

        UUID unrelatedRunId = UUID.randomUUID();

        MedicineRedistributionRun involvedRun =
                mockSuccessfulRun(redistributionRunId);

        MedicineRedistributionRun unrelatedRun =
                mockSuccessfulRun(unrelatedRunId);

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        when(runRepository.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt")
        )).thenReturn(List.of(involvedRun, unrelatedRun));

        when(recommendationRepository.existsByRunIdAndFacilityInvolved(
                redistributionRunId,
                facilityId
        )).thenReturn(true);

        when(recommendationRepository.existsByRunIdAndFacilityInvolved(
                unrelatedRunId,
                facilityId
        )).thenReturn(false);

        mockMvc.perform(
                        get("/api/v1/redistribution/runs")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].redistributionRunId")
                        .value(redistributionRunId.toString()));
    }

    @Test
    void hospitalAdminCannotRetrieveUnrelatedRedistributionRun()
            throws Exception {

        String token = generateToken(
                hospitalAdminId,
                "HOSPITAL_ADMIN"
        );

        MedicineRedistributionRun run =
                mockSuccessfulRun(redistributionRunId);

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        when(runRepository.findById(redistributionRunId))
                .thenReturn(Optional.of(run));

        when(recommendationRepository.existsByRunIdAndFacilityInvolved(
                redistributionRunId,
                facilityId
        )).thenReturn(false);

        mockMvc.perform(
                        get("/api/v1/redistribution/runs/{runId}",
                                redistributionRunId)
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void hospitalAdminReceivesOnlyTheirFacilityRecommendations()
            throws Exception {

        String token = generateToken(
                hospitalAdminId,
                "HOSPITAL_ADMIN"
        );

        MedicineRedistributionRun run =
                mockSuccessfulRun(redistributionRunId);

        when(accessService.requireDemandAnalysisViewer(hospitalAdminId))
                .thenReturn(facilityId);

        when(runRepository.findById(redistributionRunId))
                .thenReturn(Optional.of(run));

        when(recommendationRepository.existsByRunIdAndFacilityInvolved(
                redistributionRunId,
                facilityId
        )).thenReturn(true);

        when(recommendationRepository
                .findByRedistributionRunIdOrderByCreatedAtAsc(
                        redistributionRunId
                )).thenReturn(List.of());

        mockMvc.perform(
                        get("/api/v1/redistribution/runs/{runId}/recommendations",
                                redistributionRunId)
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(recommendationRepository)
                .findByRedistributionRunIdOrderByCreatedAtAsc(
                        redistributionRunId
                );
    }

    @Test
    void missingRedistributionRunReturns404()
            throws Exception {

        String token = generateToken(
                districtAdminId,
                "DISTRICT_ADMIN"
        );

        when(accessService.requireDemandAnalysisViewer(districtAdminId))
                .thenReturn(null);

        when(runRepository.findById(redistributionRunId))
                .thenReturn(Optional.empty());

        mockMvc.perform(
                        get("/api/v1/redistribution/runs/{runId}",
                                redistributionRunId)
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isNotFound());
    }
}
