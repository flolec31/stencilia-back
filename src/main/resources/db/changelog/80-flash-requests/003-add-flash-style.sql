--liquibase formatted sql

--changeset flolec:003-add-flash-style
ALTER TABLE flash
    ADD COLUMN style VARCHAR(30) NOT NULL DEFAULT 'OTHER_UNKNOWN';
-- The default only fills existing flashes: from now on the artist chooses the style.
ALTER TABLE flash ALTER COLUMN style DROP DEFAULT;
--rollback ALTER TABLE flash DROP COLUMN style;
