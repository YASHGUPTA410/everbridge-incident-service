package com.everbridge.incident.dto;

import com.everbridge.incident.domain.model.Severity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Payload required to create/intake a new emergency field incident")
public class CreateIncidentRequest {

    @NotBlank(message = "Title is required and cannot be blank")
    @Schema(description = "Descriptive title of the field incident", example = "Facility power outage in building B")
    private String title;

    @NotNull(message = "Severity is required (LOW, MEDIUM, HIGH, CRITICAL)")
    @Schema(description = "Severity level of the incident", example = "CRITICAL")
    private Severity severity;

    @NotBlank(message = "reportedBy is required and cannot be blank")
    @Schema(description = "Operator, system, or responder reporting the incident", example = "OpsCenter-12")
    private String reportedBy;

    @Schema(description = "Optional external reference ID. Resending the same ID is processed idempotently", example = "REF-OUTAGE-99")
    private String externalReferenceId;
}
