-- FIX-020: cars and their memberships (docs/database.md §2).

CREATE TABLE projects (
    id              BINARY(16)    NOT NULL,
    owner_id        BINARY(16)    NOT NULL,
    brand           VARCHAR(60)   NOT NULL,
    model           VARCHAR(60)   NOT NULL,
    version         VARCHAR(60)   NULL,
    year            SMALLINT      NOT NULL,
    power_hp        INT           NULL,
    displacement_cc INT           NULL,
    fuel_type       VARCHAR(20)   NOT NULL,
    chassis         VARCHAR(60)   NULL,
    body_type       VARCHAR(40)   NULL,
    mileage_km      INT           NULL,
    color_hex       CHAR(7)       NULL,
    initial_cost    DECIMAL(12,2) NULL,
    notes           TEXT          NULL,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    CONSTRAINT pk_projects PRIMARY KEY (id),
    CONSTRAINT fk_projects_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT ck_projects_fuel_type
        CHECK (fuel_type IN ('PETROL', 'DIESEL', 'HYBRID', 'ELECTRIC', 'LPG', 'OTHER'))
);

CREATE INDEX ix_projects_owner ON projects (owner_id);

CREATE TABLE project_members (
    id         BINARY(16)  NOT NULL,
    project_id BINARY(16)  NOT NULL,
    user_id    BINARY(16)  NOT NULL,
    role       VARCHAR(20) NOT NULL,
    joined_at  DATETIME(6) NOT NULL,
    CONSTRAINT pk_project_members PRIMARY KEY (id),
    CONSTRAINT uk_project_members_project_user UNIQUE (project_id, user_id),
    CONSTRAINT fk_project_members_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_project_members_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_project_members_role CHECK (role IN ('OWNER', 'MEMBER'))
);

CREATE INDEX ix_project_members_user ON project_members (user_id);
