-- W5.S2 (ADR-015): a deleted component or person stays as a row marked deleted. Bugs keep naming it, as the
-- legacy bugs kept the object (BHV-040); every list and lookup leaves it out.
ALTER TABLE component ADD COLUMN deleted BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE person ADD COLUMN deleted BOOLEAN DEFAULT FALSE NOT NULL;
