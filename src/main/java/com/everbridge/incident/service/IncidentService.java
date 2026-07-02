package com.everbridge.incident.service;

import com.everbridge.incident.domain.model.Incident;
import com.everbridge.incident.domain.model.IncidentHistory;
import com.everbridge.incident.domain.model.IncidentStatus;
import com.everbridge.incident.domain.model.Severity;
import com.everbridge.incident.dto.*;
import com.everbridge.incident.exception.DuplicateReferenceIdException;
import com.everbridge.incident.exception.IncidentNotFoundException;
import com.everbridge.incident.exception.InvalidStatusTransitionException;
import com.everbridge.incident.repository.IncidentHistoryRepository;
import com.everbridge.incident.repository.IncidentRepository;
import com.everbridge.incident.repository.IncidentSpecification;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static net.logstash.logback.argument.StructuredArguments.kv;

@Service
@RequiredArgsConstructor
public class IncidentService {

    private static final Logger log = LoggerFactory.getLogger(IncidentService.class);

    private final IncidentRepository incidentRepository;
    private final IncidentHistoryRepository historyRepository;

    /**
     * Handles creation/intake of an incident. Implements idempotency check if externalReferenceId is supplied.
     */
    @Transactional
    public CreateIncidentResult createIncident(CreateIncidentRequest request) {
        String externalRefId = request.getExternalReferenceId();

        if (StringUtils.hasText(externalRefId)) {
            Optional<Incident> existingOpt = incidentRepository.findByExternalReferenceId(externalRefId);
            if (existingOpt.isPresent()) {
                Incident existing = existingOpt.get();
                // Compare payload details to determine retry vs. conflict
                boolean matches = existing.getTitle().equals(request.getTitle())
                        && existing.getSeverity() == request.getSeverity()
                        && existing.getReportedBy().equals(request.getReportedBy());

                if (matches) {
                    log.info("Duplicate incident report received (idempotent retry). Returning existing incident. {}",
                            kv("externalReferenceId", externalRefId),
                            kv("incidentId", existing.getId()),
                            kv("severity", existing.getSeverity().name())
                    );
                    return new CreateIncidentResult(existing, true);
                } else {
                    log.warn("Conflict detected for externalReferenceId: request details do not match existing. {}",
                            kv("externalReferenceId", externalRefId),
                            kv("existingIncidentId", existing.getId())
                    );
                    throw new DuplicateReferenceIdException(externalRefId);
                }
            }
        }

        // Create new incident
        Incident incident = Incident.builder()
                .title(request.getTitle())
                .severity(request.getSeverity())
                .reportedBy(request.getReportedBy())
                .externalReferenceId(request.getExternalReferenceId())
                .status(IncidentStatus.REPORTED)
                .build();

        Incident savedIncident = incidentRepository.save(incident);

        // Record history event
        IncidentHistory history = IncidentHistory.builder()
                .incidentId(savedIncident.getId())
                .action("CREATED")
                .description("Incident intake completed. Initial severity: " + savedIncident.getSeverity())
                .newValue(IncidentStatus.REPORTED.name())
                .performedBy(savedIncident.getReportedBy())
                .build();

        historyRepository.save(history);

        log.info("New incident created successfully. {}",
                kv("incidentId", savedIncident.getId()),
                kv("severity", savedIncident.getSeverity().name()),
                kv("reportedBy", savedIncident.getReportedBy()),
                kv("externalReferenceId", savedIncident.getExternalReferenceId())
        );

        return new CreateIncidentResult(savedIncident, false);
    }

    /**
     * Retrieves an incident entity by ID.
     */
    @Transactional(readOnly = true)
    public Incident getIncidentById(UUID id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> new IncidentNotFoundException(id));
    }

    /**
     * Retrieves detail response containing incident and its audit logs.
     */
    @Transactional(readOnly = true)
    public IncidentDetailResponse getIncidentDetailById(UUID id) {
        Incident incident = getIncidentById(id);
        List<IncidentHistoryResponse> history = historyRepository.findByIncidentIdOrderByTimestampDesc(id)
                .stream()
                .map(IncidentHistoryResponse::fromEntity)
                .collect(Collectors.toList());

        return IncidentDetailResponse.builder()
                .incident(IncidentResponse.fromEntity(incident))
                .history(history)
                .build();
    }

    /**
     * Lists incidents with dynamic filtering and pagination.
     */
    @Transactional(readOnly = true)
    public Page<IncidentResponse> listIncidents(Severity severity, IncidentStatus status, String reportedBy, Pageable pageable) {
        Specification<Incident> spec = IncidentSpecification.filterBy(severity, status, reportedBy);
        return incidentRepository.findAll(spec, pageable)
                .map(IncidentResponse::fromEntity);
    }

    /**
     * Updates an incident status enforcing forward progress.
     */
    @Transactional
    public Incident updateIncidentStatus(UUID id, UpdateStatusRequest request) {
        Incident incident = getIncidentById(id);
        IncidentStatus current = incident.getStatus();
        IncidentStatus target = request.getStatus();

        if (current == target) {
            // Self-transition is a no-op
            return incident;
        }

        // Validate state transitions (forward progress only)
        if (current == IncidentStatus.CLOSED) {
            log.warn("Failed status update: incident is in terminal state CLOSED. {}", kv("incidentId", id));
            throw new InvalidStatusTransitionException("Cannot transition status of a CLOSED incident.");
        }

        if (target.ordinal() < current.ordinal()) {
            log.warn("Failed status update: backward transition is disallowed. {}",
                    kv("incidentId", id),
                    kv("currentStatus", current.name()),
                    kv("targetStatus", target.name())
            );
            throw new InvalidStatusTransitionException(current, target);
        }

        // Apply transition
        incident.setStatus(target);
        Incident updatedIncident = incidentRepository.save(incident);

        // Record history event
        IncidentHistory history = IncidentHistory.builder()
                .incidentId(updatedIncident.getId())
                .action("STATUS_CHANGED")
                .description("Status updated from " + current + " to " + target)
                .previousValue(current.name())
                .newValue(target.name())
                .performedBy(request.getUpdatedBy())
                .build();

        historyRepository.save(history);

        log.info("Incident status updated successfully. {}",
                kv("incidentId", updatedIncident.getId()),
                kv("previousStatus", current.name()),
                kv("newStatus", target.name()),
                kv("updatedBy", request.getUpdatedBy())
        );

        return updatedIncident;
    }

    /**
     * Helper record to bundle incident and duplicate flag.
     */
    public record CreateIncidentResult(Incident incident, boolean isDuplicate) {}
}
