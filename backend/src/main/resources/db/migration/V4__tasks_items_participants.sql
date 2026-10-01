-- FIX-030: tasks, their items and participants (docs/database.md §2).

CREATE TABLE tasks (
    id                         BINARY(16)   NOT NULL,
    project_id                 BINARY(16)   NOT NULL,
    category                   VARCHAR(20)  NOT NULL,
    title                      VARCHAR(200) NOT NULL,
    description                TEXT         NULL,
    priority                   VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM',
    status                     VARCHAR(20)  NOT NULL DEFAULT 'READY',
    sort_order                 INT          NOT NULL,
    estimated_duration_minutes INT          NULL,
    scheduled_start_at         DATETIME(6)  NULL,
    scheduled_duration_minutes INT          NULL,
    created_by                 BINARY(16)   NOT NULL,
    created_at                 DATETIME(6)  NOT NULL,
    updated_at                 DATETIME(6)  NOT NULL,
    CONSTRAINT pk_tasks PRIMARY KEY (id),
    CONSTRAINT fk_tasks_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_tasks_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_tasks_category CHECK (category IN ('EXTERIOR', 'INTERIOR', 'ENGINE')),
    CONSTRAINT ck_tasks_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT ck_tasks_status CHECK (status IN ('TODO', 'READY', 'SCHEDULED', 'IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_tasks_schedule CHECK (
        (scheduled_start_at IS NULL AND scheduled_duration_minutes IS NULL)
        OR (scheduled_start_at IS NOT NULL AND scheduled_duration_minutes IS NOT NULL
            AND status IN ('SCHEDULED', 'IN_PROGRESS'))
    )
);

CREATE INDEX ix_tasks_project_category_sort ON tasks (project_id, category, sort_order);
CREATE INDEX ix_tasks_project_status ON tasks (project_id, status);
CREATE INDEX ix_tasks_scheduled_start ON tasks (scheduled_start_at);

CREATE TABLE task_items (
    id         BINARY(16)    NOT NULL,
    task_id    BINARY(16)    NOT NULL,
    type       VARCHAR(20)   NOT NULL,
    name       VARCHAR(200)  NOT NULL,
    quantity   DECIMAL(10,2) NOT NULL DEFAULT 1,
    unit_price DECIMAL(12,2) NULL,
    url        VARCHAR(2048) NULL,
    notes      TEXT          NULL,
    available  BOOLEAN       NOT NULL DEFAULT FALSE,
    sort_order INT           NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    updated_at DATETIME(6)   NOT NULL,
    CONSTRAINT pk_task_items PRIMARY KEY (id),
    CONSTRAINT fk_task_items_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT ck_task_items_type CHECK (type IN ('PART', 'TOOL')),
    CONSTRAINT ck_task_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_task_items_unit_price CHECK (unit_price IS NULL OR unit_price >= 0)
);

CREATE INDEX ix_task_items_task_type_sort ON task_items (task_id, type, sort_order);

CREATE TABLE task_participants (
    id        BINARY(16)  NOT NULL,
    task_id   BINARY(16)  NOT NULL,
    user_id   BINARY(16)  NOT NULL,
    joined_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_task_participants PRIMARY KEY (id),
    CONSTRAINT uk_task_participants_task_user UNIQUE (task_id, user_id),
    CONSTRAINT fk_task_participants_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_participants_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX ix_task_participants_user ON task_participants (user_id);
