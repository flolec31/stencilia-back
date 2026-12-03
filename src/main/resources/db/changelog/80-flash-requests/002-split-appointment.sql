--liquibase formatted sql

--changeset flolec:002-split-appointment
CREATE TABLE custom_appointment
(
    appointment_id UUID NOT NULL,
    description    TEXT NOT NULL,
    CONSTRAINT pk_custom_appointment PRIMARY KEY (appointment_id),
    CONSTRAINT fk_custom_appointment_appointment FOREIGN KEY (appointment_id) REFERENCES appointment (id) ON DELETE CASCADE
);
CREATE TABLE flash_appointment
(
    appointment_id UUID          NOT NULL,
    image_key      VARCHAR(1024) NOT NULL,
    caption        VARCHAR(255)  NOT NULL,
    precisions     TEXT,
    CONSTRAINT pk_flash_appointment PRIMARY KEY (appointment_id),
    CONSTRAINT fk_flash_appointment_appointment FOREIGN KEY (appointment_id) REFERENCES appointment (id) ON DELETE CASCADE
);
INSERT INTO custom_appointment (appointment_id, description)
SELECT id, tattoo_description FROM appointment;
ALTER TABLE appointment DROP COLUMN tattoo_description;
--rollback ALTER TABLE appointment ADD COLUMN tattoo_description TEXT;
--rollback UPDATE appointment a SET tattoo_description = c.description FROM custom_appointment c WHERE c.appointment_id = a.id;
--rollback UPDATE appointment a SET tattoo_description = COALESCE(f.precisions, f.caption) FROM flash_appointment f WHERE f.appointment_id = a.id;
--rollback ALTER TABLE appointment ALTER COLUMN tattoo_description SET NOT NULL;
--rollback DROP TABLE flash_appointment;
--rollback DROP TABLE custom_appointment;
