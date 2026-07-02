-- Drop tables if they exist to ensure clean setup
DROP TABLE IF EXISTS incident_history;
DROP TABLE IF EXISTS incidents;

-- Create incidents table
CREATE TABLE incidents (
    id UUID NOT NULL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    severity VARCHAR(50) NOT NULL,
    reported_by VARCHAR(255) NOT NULL,
    external_reference_id VARCHAR(255) NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- Create incident_history audit table
CREATE TABLE incident_history (
    id UUID NOT NULL PRIMARY KEY,
    incident_id UUID NOT NULL,
    action VARCHAR(100) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    previous_value VARCHAR(50) NULL,
    new_value VARCHAR(50) NULL,
    performed_by VARCHAR(255) NOT NULL,
    timestamp TIMESTAMP NOT NULL,
    CONSTRAINT fk_history_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE CASCADE
);

-- Performance optimizing indices
CREATE INDEX idx_external_ref_id ON incidents(external_reference_id);
CREATE INDEX idx_severity ON incidents(severity);
CREATE INDEX idx_status ON incidents(status);
CREATE INDEX idx_history_incident_id ON incident_history(incident_id);
CREATE INDEX idx_history_timestamp ON incident_history(timestamp);
