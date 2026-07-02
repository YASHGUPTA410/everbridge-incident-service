package com.everbridge.incident.exception;

import java.util.UUID;

public class IncidentNotFoundException extends RuntimeException {
    public IncidentNotFoundException(UUID id) {
        super("Incident with ID " + id + " not found.");
    }
}
