package com.everbridge.incident.domain.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "incident_history",
    indexes = {
        @Index(name = "idx_history_incident_id", columnList = "incidentId"),
        @Index(name = "idx_history_timestamp", columnList = "timestamp")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class IncidentHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @EqualsAndHashCode.Include
    private UUID id;

    @Column(nullable = false)
    private UUID incidentId;

    @Column(nullable = false)
    private String action; // e.g. CREATED, STATUS_CHANGED, SEVERITY_CHANGED

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = true)
    private String previousValue;

    @Column(nullable = true)
    private String newValue;

    @Column(nullable = false)
    private String performedBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant timestamp;
}
