package com.everbridge.incident.dto;

import com.everbridge.incident.domain.model.IncidentStatus;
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
@Schema(description = "Payload required to update an incident's lifecycle status")
public class UpdateStatusRequest {

    @NotNull(message = "Status is required (REPORTED, INVESTIGATING, RESOLVED, CLOSED)")
    @Schema(description = "The target status to transition to. Transition must proceed forward", example = "INVESTIGATING")
    private IncidentStatus status;

    @NotBlank(message = "updatedBy is required and cannot be blank")
    @Schema(description = "The name or ID of the operator making the update", example = "Operator-9")
    private String updatedBy;
}
