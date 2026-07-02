package com.everbridge.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentDetailResponse {
    private IncidentResponse incident;
    private List<IncidentHistoryResponse> history;
}
