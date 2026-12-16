-- W19.S1 (ADR-022), as Flyway's V6 on the Java back end: when each bug was last changed, and who filed it. A
-- bug from before was last changed, as far as anyone knows, when it was filed; who filed it isn't known.
ALTER TABLE bug ADD COLUMN updated_date TEXT;
ALTER TABLE bug ADD COLUMN reporter_id INTEGER;
UPDATE bug SET updated_date = open_date;
