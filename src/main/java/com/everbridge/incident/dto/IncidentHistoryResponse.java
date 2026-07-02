package com.everbridge.incident.dto;

import com.everbridge.incident.domain.model.IncidentHistory;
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
public class IncidentHistoryResponse {
    private UUID id;
    private UUID incidentId;
    private String action;
    private String description;
    private String previousValue;
    private String newValue;
    private String performedBy;
    private Instant timestamp;

    public static IncidentHistoryResponse fromEntity(IncidentHistory history) {
        return IncidentHistoryResponse.builder()
                .id(history.getId())
                .incidentId(history.getIncidentId())
                .action(history.getAction())
                .description(history.getDescription())
                .previousValue(history.getPreviousValue())
                .newValue(history.getNewValue())
                .performedBy(history.getPerformedBy())
                .timestamp(history.getTimestamp())
                .build();
    }
}
