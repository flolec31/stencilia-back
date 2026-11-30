--liquibase formatted sql

--changeset flolec:003-add-flash-style
ALTER TABLE flash
    ADD COLUMN style VARCHAR(30) NOT NULL DEFAULT 'OTHER_UNKNOWN';
--rollback ALTER TABLE flash DROP COLUMN style;
