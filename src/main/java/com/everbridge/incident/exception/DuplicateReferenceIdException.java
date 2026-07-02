package com.everbridge.incident.exception;

public class DuplicateReferenceIdException extends RuntimeException {
    public DuplicateReferenceIdException(String refId) {
        super("An incident with external reference ID '" + refId + "' already exists with different payload details.");
    }
}
