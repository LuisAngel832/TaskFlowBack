-- Una tarea puede quedarse sin fecha de vencimiento.
ALTER TABLE tasks ALTER COLUMN due_date DROP NOT NULL;
