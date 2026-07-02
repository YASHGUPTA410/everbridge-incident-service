package com.everbridge.incident.controller;

import com.everbridge.incident.domain.model.Incident;
import com.everbridge.incident.domain.model.IncidentStatus;
import com.everbridge.incident.domain.model.Severity;
import com.everbridge.incident.dto.CreateIncidentRequest;
import com.everbridge.incident.dto.UpdateStatusRequest;
import com.everbridge.incident.repository.IncidentHistoryRepository;
import com.everbridge.incident.repository.IncidentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IncidentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private IncidentHistoryRepository historyRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void clearDatabase() {
        historyRepository.deleteAll();
        incidentRepository.deleteAll();
    }

    @Test
    void testCreateIncident_success() throws Exception {
        CreateIncidentRequest request = CreateIncidentRequest.builder()
                .title("Chemical leak in lab B")
                .severity(Severity.CRITICAL)
                .reportedBy("Dr.Smith")
                .externalReferenceId("REF-999")
                .build();

        mockMvc.perform(post("/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(header().doesNotExist("X-Incident-Duplicate"))
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.title", is("Chemical leak in lab B")))
                .andExpect(jsonPath("$.severity", is("CRITICAL")))
                .andExpect(jsonPath("$.reportedBy", is("Dr.Smith")))
                .andExpect(jsonPath("$.externalReferenceId", is("REF-999")))
                .andExpect(jsonPath("$.status", is("REPORTED")));
    }

    @Test
    void testCreateIncident_validationFailed() throws Exception {
        CreateIncidentRequest request = CreateIncidentRequest.builder()
                .severity(Severity.MEDIUM)
                .build();

        mockMvc.perform(post("/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.code", is("VALIDATION_FAILED")))
                .andExpect(jsonPath("$.details", hasSize(2)));
    }

    @Test
    void testCreateIncident_idempotentDuplicate() throws Exception {
        CreateIncidentRequest request = CreateIncidentRequest.builder()
                .title("Water leak on floor 3")
                .severity(Severity.LOW)
                .reportedBy("FacilitiesDept")
                .externalReferenceId("REF-WATER")
                .build();

        // 1st request
        mockMvc.perform(post("/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // 2nd request - returns 200 OK idempotently
        mockMvc.perform(post("/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(header().string("X-Incident-Duplicate", "true"))
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.externalReferenceId", is("REF-WATER")));
    }

    @Test
    void testCreateIncident_duplicateIdDifferentPayload_conflict() throws Exception {
        CreateIncidentRequest request1 = CreateIncidentRequest.builder()
                .title("Water leak on floor 3")
                .severity(Severity.LOW)
                .reportedBy("FacilitiesDept")
                .externalReferenceId("REF-WATER")
                .build();

        CreateIncidentRequest request2 = CreateIncidentRequest.builder()
                .title("Power outage on floor 3")
                .severity(Severity.LOW)
                .reportedBy("FacilitiesDept")
                .externalReferenceId("REF-WATER")
                .build();

        // 1st request
        mockMvc.perform(post("/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request1)))
                .andExpect(status().isCreated());

        // 2nd request - conflict
        mockMvc.perform(post("/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request2)))
                .andExpect(status().isConflict())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.code", is("DUPLICATE_REFERENCE_ID")))
                .andExpect(jsonPath("$.message", containsString("REF-WATER")));
    }

    @Test
    void testGetIncident_success() throws Exception {
        Incident incident = Incident.builder()
                .title("Active Fire Drill")
                .severity(Severity.MEDIUM)
                .reportedBy("SafetyWarden")
                .status(IncidentStatus.REPORTED)
                .build();
        Incident saved = incidentRepository.save(incident);

        mockMvc.perform(get("/incidents/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.incident.id", is(saved.getId().toString())))
                .andExpect(jsonPath("$.incident.title", is("Active Fire Drill")))
                .andExpect(jsonPath("$.history", hasSize(0)));
    }

    @Test
    void testGetIncident_notFound() throws Exception {
        mockMvc.perform(get("/incidents/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.code", is("INCIDENT_NOT_FOUND")));
    }

    @Test
    void testUpdateStatus_success() throws Exception {
        Incident incident = Incident.builder()
                .title("Intruder alarm zone 4")
                .severity(Severity.HIGH)
                .reportedBy("SecuritySec")
                .status(IncidentStatus.REPORTED)
                .build();
        Incident saved = incidentRepository.save(incident);

        UpdateStatusRequest update = UpdateStatusRequest.builder()
                .status(IncidentStatus.INVESTIGATING)
                .updatedBy("Dispatcher-9")
                .build();

        mockMvc.perform(patch("/incidents/" + saved.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.status", is("INVESTIGATING")));

        // Verify history endpoint returns the audit record
        mockMvc.perform(get("/incidents/" + saved.getId() + "/history"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].action", is("STATUS_CHANGED")))
                .andExpect(jsonPath("$[0].previousValue", is("REPORTED")))
                .andExpect(jsonPath("$[0].newValue", is("INVESTIGATING")))
                .andExpect(jsonPath("$[0].performedBy", is("Dispatcher-9")));
    }

    @Test
    void testUpdateStatus_invalidTransition() throws Exception {
        Incident incident = Incident.builder()
                .title("Intruder alarm zone 4")
                .severity(Severity.HIGH)
                .reportedBy("SecuritySec")
                .status(IncidentStatus.CLOSED)
                .build();
        Incident saved = incidentRepository.save(incident);

        UpdateStatusRequest update = UpdateStatusRequest.builder()
                .status(IncidentStatus.RESOLVED)
                .updatedBy("Dispatcher-9")
                .build();

        mockMvc.perform(patch("/incidents/" + saved.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.status", is(422)))
                .andExpect(jsonPath("$.code", is("INVALID_STATUS_TRANSITION")));
    }

    @Test
    void testListIncidents_withFilters() throws Exception {
        Incident incident1 = Incident.builder()
                .title("Tornado Warning")
                .severity(Severity.CRITICAL)
                .reportedBy("NationalWeatherService")
                .status(IncidentStatus.REPORTED)
                .build();
        Incident incident2 = Incident.builder()
                .title("Minor server lag")
                .severity(Severity.LOW)
                .reportedBy("ITOps")
                .status(IncidentStatus.INVESTIGATING)
                .build();

        incidentRepository.save(incident1);
        incidentRepository.save(incident2);

        // Filter by CRITICAL severity (returns page containing Tornado Warning)
        mockMvc.perform(get("/incidents?severity=CRITICAL"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title", is("Tornado Warning")))
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.totalPages", is(1)));

        // Filter by reportedBy (partial matching, returns Minor server lag)
        mockMvc.perform(get("/incidents?reportedBy=IT"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title", is("Minor server lag")))
                .andExpect(jsonPath("$.totalElements", is(1)));
    }
}
