package com.everbridge.incident.dto;

import com.everbridge.incident.domain.model.Incident;
import com.everbridge.incident.domain.model.IncidentStatus;
import com.everbridge.incident.domain.model.Severity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentResponse {
    private UUID id;
    private String title;
    private Severity severity;
    private String reportedBy;
    private String externalReferenceId;
    private IncidentStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    public static IncidentResponse fromEntity(Incident incident) {
        return IncidentResponse.builder()
                .id(incident.getId())
                .title(incident.getTitle())
                .severity(incident.getSeverity())
                .reportedBy(incident.getReportedBy())
                .externalReferenceId(incident.getExternalReferenceId())
                .status(incident.getStatus())
                .createdAt(incident.getCreatedAt())
                .updatedAt(incident.getUpdatedAt())
                .build();
    }
}
