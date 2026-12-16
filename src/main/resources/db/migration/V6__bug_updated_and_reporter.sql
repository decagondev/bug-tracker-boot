-- W19.S1 (ADR-022): when each bug was last changed, and who filed it. A bug from before was last changed,
-- as far as anyone knows, when it was filed; who filed it isn't known, so it names no one.
ALTER TABLE bug ADD COLUMN updated_date TIMESTAMP;
ALTER TABLE bug ADD COLUMN reporter_id INTEGER;
UPDATE bug SET updated_date = open_date;
