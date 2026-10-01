-- FIX-050: reusable invitation links to a car (docs/database.md §2).

CREATE TABLE project_invitations (
    id         BINARY(16)  NOT NULL,
    project_id BINARY(16)  NOT NULL,
    created_by BINARY(16)  NOT NULL,
    token_hash BINARY(32)  NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_project_invitations PRIMARY KEY (id),
    CONSTRAINT uk_project_invitations_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_project_invitations_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_project_invitations_created_by FOREIGN KEY (created_by) REFERENCES users (id)
);

CREATE INDEX ix_project_invitations_project ON project_invitations (project_id);
