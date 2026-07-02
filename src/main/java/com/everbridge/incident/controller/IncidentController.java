package com.everbridge.incident.controller;

import com.everbridge.incident.domain.model.Incident;
import com.everbridge.incident.domain.model.IncidentStatus;
import com.everbridge.incident.domain.model.Severity;
import com.everbridge.incident.dto.*;
import com.everbridge.incident.service.IncidentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/incidents")
@RequiredArgsConstructor
@Tag(name = "Incidents API", description = "Intake, lifecycle management, tracing, and dynamic query endpoints for emergency incidents")
public class IncidentController {

    private final IncidentService incidentService;

    @Operation(
            summary = "Intake a new incident report",
            description = "Creates a new incident record. Supports idempotent retries: sending the exact same payload " +
                          "twice returns 200 OK (marked with duplicate header) instead of throwing an error or creating a duplicate."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Incident successfully created",
                    headers = @Header(name = "X-Correlation-ID", description = "Request trace correlation ID", schema = @Schema(type = "string"))
            ),
            @ApiResponse(
                    responseCode = "200",
                    description = "Idempotent duplicate retry accepted",
                    headers = {
                            @Header(name = "X-Incident-Duplicate", description = "Duplicate report flag", schema = @Schema(type = "boolean")),
                            @Header(name = "X-Correlation-ID", description = "Request trace correlation ID", schema = @Schema(type = "string"))
                    }
            ),
            @ApiResponse(responseCode = "400", description = "Validation failed", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Conflict on externalReferenceId with different payload details", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<IncidentResponse> createIncident(@Valid @RequestBody CreateIncidentRequest request) {
        IncidentService.CreateIncidentResult result = incidentService.createIncident(request);
        IncidentResponse response = IncidentResponse.fromEntity(result.incident());

        if (result.isDuplicate()) {
            return ResponseEntity.ok()
                    .header("X-Incident-Duplicate", "true")
                    .body(response);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
            summary = "Retrieve a single incident by ID",
            description = "Loads basic details of an incident along with its complete, chronological lifecycle audit history."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Incident detailed logs successfully loaded"),
            @ApiResponse(responseCode = "404", description = "Incident not found", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}")
    public ResponseEntity<IncidentDetailResponse> getIncident(
            @Parameter(description = "Internal unique identifier (UUID) of the incident") @PathVariable UUID id) {
        IncidentDetailResponse response = incidentService.getIncidentDetailById(id);
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "List and filter incidents with pagination",
            description = "Retrieves a paginated list of incidents. Allows optional filtering by severity, status, and reporter name."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of incidents retrieved successfully")
    })
    @GetMapping
    public ResponseEntity<Page<IncidentResponse>> listIncidents(
            @Parameter(description = "Optional filter: Severity of the incident") @RequestParam(required = false) Severity severity,
            @Parameter(description = "Optional filter: Status of the incident") @RequestParam(required = false) IncidentStatus status,
            @Parameter(description = "Optional filter: Reporter username/name (partial match)") @RequestParam(required = false) String reportedBy,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = org.springframework.data.domain.Sort.Direction.DESC) Pageable pageable) {
        Page<IncidentResponse> response = incidentService.listIncidents(severity, status, reportedBy, pageable);
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Transition incident status",
            description = "Updates the state of an active incident. Enforces forward progress constraints. CLOSED incidents cannot be modified."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request format", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Incident not found", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity: invalid lifecycle status movement", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/{id}/status")
    public ResponseEntity<IncidentResponse> updateStatus(
            @Parameter(description = "UUID of the incident to modify") @PathVariable UUID id,
            @Valid @RequestBody UpdateStatusRequest request) {
        Incident updated = incidentService.updateIncidentStatus(id, request);
        return ResponseEntity.ok(IncidentResponse.fromEntity(updated));
    }

    @Operation(
            summary = "Retrieve standalone incident audit trail history",
            description = "Loads all state changes, timestamps, and performing users for an incident."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Audit log records loaded successfully"),
            @ApiResponse(responseCode = "404", description = "Incident not found", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}/history")
    public ResponseEntity<List<IncidentHistoryResponse>> getIncidentHistory(
            @Parameter(description = "UUID of the incident") @PathVariable UUID id) {
        IncidentDetailResponse detail = incidentService.getIncidentDetailById(id);
        return ResponseEntity.ok(detail.getHistory());
    }
}
