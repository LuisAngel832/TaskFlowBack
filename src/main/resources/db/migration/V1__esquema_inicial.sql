-- Estructura de partida. Solo se ejecuta en bases vacías: una base anterior a Flyway ya la tiene.
-- No edites una migración ya aplicada: Flyway lo detecta y la aplicación no arranca.
-- Para cambiar la base, añade el archivo siguiente: V3__..., V4__...

CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    name          VARCHAR(50)  NOT NULL,
    email         VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

-- La clave foránea conserva el nombre que le puso Hibernate, igual que en las bases existentes.
CREATE TABLE user_roles (
    user_id BIGINT       NOT NULL CONSTRAINT fkhfh9dx7w3ubf1co1vdev94g3f REFERENCES users (id),
    role    VARCHAR(255) CHECK (role IN ('USER', 'ADMIN'))
);

CREATE TABLE projects (
    id                 BIGSERIAL    PRIMARY KEY,
    name               VARCHAR(100) NOT NULL,
    description        TEXT,
    owner_id           BIGINT       NOT NULL CONSTRAINT fk_owner REFERENCES users (id) ON DELETE CASCADE,
    created_by         VARCHAR(255),
    created_date       TIMESTAMP,
    last_modified_by   VARCHAR(255),
    last_modified_date TIMESTAMP
);

CREATE TABLE project_members (
    project_id BIGINT    NOT NULL CONSTRAINT fk_project REFERENCES projects (id) ON DELETE CASCADE,
    user_id    BIGINT    NOT NULL CONSTRAINT fk_user REFERENCES users (id) ON DELETE CASCADE,
    joined_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (project_id, user_id)
);

CREATE INDEX idx_project_members_user ON project_members (user_id);

CREATE TABLE tasks (
    id                 BIGSERIAL    PRIMARY KEY,
    title              VARCHAR(100) NOT NULL,
    description        TEXT,
    status             VARCHAR(255) DEFAULT 'TO_DO',
    priority           VARCHAR(255) DEFAULT 'MEDIUM',
    due_date           TIMESTAMP,
    project_id         BIGINT       NOT NULL CONSTRAINT fk_task_project REFERENCES projects (id) ON DELETE CASCADE,
    assigned_to        BIGINT       CONSTRAINT fk_task_user REFERENCES users (id) ON DELETE SET NULL,
    created_by         VARCHAR(255),
    created_date       TIMESTAMP,
    last_modified_by   VARCHAR(255),
    last_modified_date TIMESTAMP
);

CREATE INDEX idx_tasks_project ON tasks (project_id);
