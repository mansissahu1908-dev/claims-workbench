ALTER TABLE adjuster ADD COLUMN username VARCHAR(50);
ALTER TABLE adjuster ADD COLUMN password_hash VARCHAR(100);
UPDATE adjuster SET username = LOWER(SUBSTRING(name, 1, POSITION(' ' IN name) - 1));
ALTER TABLE adjuster ALTER COLUMN username SET NOT NULL;
ALTER TABLE adjuster ADD CONSTRAINT adjuster_username_unique UNIQUE (username);
