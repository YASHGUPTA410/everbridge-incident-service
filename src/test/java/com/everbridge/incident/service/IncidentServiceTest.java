package com.everbridge.incident.service;

import com.everbridge.incident.domain.model.Incident;
import com.everbridge.incident.domain.model.IncidentHistory;
import com.everbridge.incident.domain.model.IncidentStatus;
import com.everbridge.incident.domain.model.Severity;
import com.everbridge.incident.dto.CreateIncidentRequest;
import com.everbridge.incident.dto.UpdateStatusRequest;
import com.everbridge.incident.exception.DuplicateReferenceIdException;
import com.everbridge.incident.exception.IncidentNotFoundException;
import com.everbridge.incident.exception.InvalidStatusTransitionException;
import com.everbridge.incident.repository.IncidentHistoryRepository;
import com.everbridge.incident.repository.IncidentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    @Mock
    private IncidentRepository incidentRepository;

    @Mock
    private IncidentHistoryRepository historyRepository;

    @InjectMocks
    private IncidentService incidentService;

    private CreateIncidentRequest basicRequest;
    private Incident savedBasicIncident;
    private UUID incidentId;

    @BeforeEach
    void setUp() {
        incidentId = UUID.randomUUID();
        basicRequest = CreateIncidentRequest.builder()
                .title("Power outage at warehouse")
                .severity(Severity.HIGH)
                .reportedBy("OpsManager")
                .externalReferenceId("REF-123")
                .build();

        savedBasicIncident = Incident.builder()
                .id(incidentId)
                .title(basicRequest.getTitle())
                .severity(basicRequest.getSeverity())
                .reportedBy(basicRequest.getReportedBy())
                .externalReferenceId(basicRequest.getExternalReferenceId())
                .status(IncidentStatus.REPORTED)
                .build();
    }

    @Test
    void createIncident_newIncident_savesAndLogsHistory() {
        when(incidentRepository.findByExternalReferenceId("REF-123")).thenReturn(Optional.empty());
        when(incidentRepository.save(any(Incident.class))).thenReturn(savedBasicIncident);

        IncidentService.CreateIncidentResult result = incidentService.createIncident(basicRequest);

        assertFalse(result.isDuplicate());
        assertEquals(incidentId, result.incident().getId());
        assertEquals(IncidentStatus.REPORTED, result.incident().getStatus());

        verify(incidentRepository).save(any(Incident.class));
        verify(historyRepository).save(any(IncidentHistory.class));
    }

    @Test
    void createIncident_duplicatePayload_returnsExistingIdempotently() {
        when(incidentRepository.findByExternalReferenceId("REF-123")).thenReturn(Optional.of(savedBasicIncident));

        IncidentService.CreateIncidentResult result = incidentService.createIncident(basicRequest);

        assertTrue(result.isDuplicate());
        assertEquals(incidentId, result.incident().getId());
        verify(incidentRepository, never()).save(any(Incident.class));
        verify(historyRepository, never()).save(any(IncidentHistory.class));
    }

    @Test
    void createIncident_duplicateIdDifferentPayload_throwsConflictException() {
        Incident differentIncident = savedBasicIncident.toBuilder()
                .title("Different Title")
                .build();
        when(incidentRepository.findByExternalReferenceId("REF-123")).thenReturn(Optional.of(differentIncident));

        assertThrows(DuplicateReferenceIdException.class, () -> incidentService.createIncident(basicRequest));
        verify(incidentRepository, never()).save(any(Incident.class));
    }

    @Test
    void updateIncidentStatus_validTransition_updatesAndSavesHistory() {
        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(savedBasicIncident));
        when(incidentRepository.save(any(Incident.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateStatusRequest statusRequest = UpdateStatusRequest.builder()
                .status(IncidentStatus.INVESTIGATING)
                .updatedBy("OperatorAlpha")
                .build();

        Incident updated = incidentService.updateIncidentStatus(incidentId, statusRequest);

        assertEquals(IncidentStatus.INVESTIGATING, updated.getStatus());
        verify(incidentRepository).save(any(Incident.class));

        ArgumentCaptor<IncidentHistory> historyCaptor = ArgumentCaptor.forClass(IncidentHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        IncidentHistory capturedHistory = historyCaptor.getValue();
        assertEquals(incidentId, capturedHistory.getIncidentId());
        assertEquals("STATUS_CHANGED", capturedHistory.getAction());
        assertEquals("REPORTED", capturedHistory.getPreviousValue());
        assertEquals("INVESTIGATING", capturedHistory.getNewValue());
        assertEquals("OperatorAlpha", capturedHistory.getPerformedBy());
    }

    @Test
    void updateIncidentStatus_selfTransition_isNoOp() {
        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(savedBasicIncident));

        UpdateStatusRequest statusRequest = UpdateStatusRequest.builder()
                .status(IncidentStatus.REPORTED)
                .updatedBy("OperatorAlpha")
                .build();

        Incident updated = incidentService.updateIncidentStatus(incidentId, statusRequest);

        assertEquals(IncidentStatus.REPORTED, updated.getStatus());
        verify(incidentRepository, never()).save(any(Incident.class));
        verify(historyRepository, never()).save(any(IncidentHistory.class));
    }

    @Test
    void updateIncidentStatus_backwardTransition_throwsException() {
        savedBasicIncident.setStatus(IncidentStatus.RESOLVED);
        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(savedBasicIncident));

        UpdateStatusRequest statusRequest = UpdateStatusRequest.builder()
                .status(IncidentStatus.INVESTIGATING)
                .updatedBy("OperatorAlpha")
                .build();

        assertThrows(InvalidStatusTransitionException.class,
                () -> incidentService.updateIncidentStatus(incidentId, statusRequest));
        verify(incidentRepository, never()).save(any(Incident.class));
    }

    @Test
    void updateIncidentStatus_fromClosedTerminalState_throwsException() {
        savedBasicIncident.setStatus(IncidentStatus.CLOSED);
        when(incidentRepository.findById(incidentId)).thenReturn(Optional.of(savedBasicIncident));

        UpdateStatusRequest statusRequest = UpdateStatusRequest.builder()
                .status(IncidentStatus.RESOLVED)
                .updatedBy("OperatorAlpha")
                .build();

        assertThrows(InvalidStatusTransitionException.class,
                () -> incidentService.updateIncidentStatus(incidentId, statusRequest));
        verify(incidentRepository, never()).save(any(Incident.class));
    }

    @Test
    void getIncidentById_nonExistent_throwsNotFoundException() {
        when(incidentRepository.findById(incidentId)).thenReturn(Optional.empty());

        assertThrows(IncidentNotFoundException.class, () -> incidentService.getIncidentById(incidentId));
    }
}
