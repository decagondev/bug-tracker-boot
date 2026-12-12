-- W5.S5 (DEV-036): each bug counts its saves, so a save from an older version is refused (optimistic locking).
ALTER TABLE bug ADD COLUMN version INTEGER DEFAULT 0 NOT NULL;
