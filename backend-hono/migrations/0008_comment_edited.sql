-- W20.S3, as Flyway's V9 on the Java back end: when a comment's author last changed its text; null for one
-- never edited.
ALTER TABLE bug_comment ADD COLUMN edited_date TEXT;
