-- W20.S3: when a comment's author last changed its text; null for one never edited.
ALTER TABLE bug_comment ADD COLUMN edited_date TIMESTAMP;
