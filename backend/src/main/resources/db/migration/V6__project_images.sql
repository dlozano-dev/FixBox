-- FIX-060: one image per slot and car (docs/database.md §2). Avatar columns already exist on users (V1).

CREATE TABLE project_images (
    id          BINARY(16)   NOT NULL,
    project_id  BINARY(16)   NOT NULL,
    slot        VARCHAR(20)  NOT NULL,
    storage_key VARCHAR(300) NOT NULL,
    thumb_key   VARCHAR(300) NOT NULL,
    width       INT          NOT NULL,
    height      INT          NOT NULL,
    size_bytes  INT          NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    CONSTRAINT pk_project_images PRIMARY KEY (id),
    CONSTRAINT uk_project_images_project_slot UNIQUE (project_id, slot),
    CONSTRAINT fk_project_images_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT ck_project_images_slot CHECK (slot IN ('MAIN', 'EXTERIOR', 'INTERIOR', 'ENGINE'))
);
