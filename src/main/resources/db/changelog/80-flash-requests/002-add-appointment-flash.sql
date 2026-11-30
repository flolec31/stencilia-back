--liquibase formatted sql

--changeset flolec:002-add-appointment-flash
ALTER TABLE appointment
    ADD COLUMN flash_image_key VARCHAR(1024),
    ADD COLUMN flash_caption VARCHAR(255),
    ALTER COLUMN tattoo_description DROP NOT NULL,
    ALTER COLUMN style DROP NOT NULL,
    ALTER COLUMN style DROP DEFAULT;
--rollback UPDATE appointment SET tattoo_description = COALESCE(flash_caption, '') WHERE tattoo_description IS NULL;
--rollback UPDATE appointment SET style = 'OTHER_UNKNOWN' WHERE style IS NULL;
--rollback ALTER TABLE appointment ALTER COLUMN style SET DEFAULT 'OTHER_UNKNOWN', ALTER COLUMN style SET NOT NULL, ALTER COLUMN tattoo_description SET NOT NULL, DROP COLUMN flash_caption, DROP COLUMN flash_image_key;
