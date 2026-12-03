--liquibase formatted sql

--changeset flolec:001-require-flash-caption
UPDATE flash SET caption = 'Flash' WHERE caption IS NULL;
ALTER TABLE flash ALTER COLUMN caption SET NOT NULL;
--rollback ALTER TABLE flash ALTER COLUMN caption DROP NOT NULL;
