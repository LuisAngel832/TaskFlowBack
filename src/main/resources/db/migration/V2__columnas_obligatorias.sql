-- La base exige lo que el código ya da por hecho: estas columnas siempre tienen un valor válido.

ALTER TABLE users ALTER COLUMN created_at SET NOT NULL;

ALTER TABLE project_members ALTER COLUMN joined_at SET NOT NULL;

-- Una base creada por Hibernate ya tiene estas dos reglas, con los mismos nombres.
ALTER TABLE tasks
    DROP CONSTRAINT IF EXISTS tasks_status_check,
    DROP CONSTRAINT IF EXISTS tasks_priority_check;

ALTER TABLE tasks
    ALTER COLUMN status SET NOT NULL,
    ALTER COLUMN priority SET NOT NULL,
    ALTER COLUMN due_date SET NOT NULL,
    ADD CONSTRAINT tasks_status_check CHECK (status IN ('TO_DO', 'IN_PROGRESS', 'DONE')),
    ADD CONSTRAINT tasks_priority_check CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH'));
