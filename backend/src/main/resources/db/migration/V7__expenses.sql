-- FIX-070: money spent on a car (docs/database.md §2).

CREATE TABLE expenses (
    id           BINARY(16)    NOT NULL,
    project_id   BINARY(16)    NOT NULL,
    task_id      BINARY(16)    NULL,
    description  VARCHAR(200)  NOT NULL,
    amount       DECIMAL(12,2) NOT NULL,
    expense_date DATE          NOT NULL,
    notes        TEXT          NULL,
    created_by   BINARY(16)    NOT NULL,
    created_at   DATETIME(6)   NOT NULL,
    updated_at   DATETIME(6)   NOT NULL,
    CONSTRAINT pk_expenses PRIMARY KEY (id),
    CONSTRAINT fk_expenses_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_expenses_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE SET NULL,
    CONSTRAINT fk_expenses_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_expenses_amount CHECK (amount >= 0)
);

CREATE INDEX ix_expenses_project_date ON expenses (project_id, expense_date);
