package com.everbridge.incident.exception;

import com.everbridge.incident.domain.model.IncidentStatus;

public class InvalidStatusTransitionException extends RuntimeException {
    public InvalidStatusTransitionException(IncidentStatus from, IncidentStatus to) {
        super("Invalid incident lifecycle transition: cannot transition from status '" + from + "' to '" + to + "'.");
    }

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
