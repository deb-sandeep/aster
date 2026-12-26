-- By the plain name, without the salt: Metformin, not Metformin Hydrochloride
CREATE TABLE chemical (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(150) NOT NULL,
    -- What it does
    action     TEXT,
    -- How it acts
    mechanism  TEXT,
    UNIQUE KEY uk_chemical_name ( name )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE composition (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    medicine_id    BIGINT NOT NULL,
    chemical_id    BIGINT NOT NULL,
    -- Both NULL if nobody knows it
    strength       DECIMAL(12,4),
    strength_unit  VARCHAR(16),
    -- In the unit of the medicine, such as 5 for 125 mg in 5 ml. NULL without a strength, or if that is in percent
    per_amount     DECIMAL(8,2),
    -- The order on the pack
    position       INT NOT NULL DEFAULT 1,
    UNIQUE KEY uk_composition ( medicine_id, chemical_id ),
    KEY ix_composition_chemical ( chemical_id ),
    CONSTRAINT fk_composition_medicine FOREIGN KEY ( medicine_id ) REFERENCES medicine ( id ) ON DELETE CASCADE,
    CONSTRAINT fk_composition_chemical FOREIGN KEY ( chemical_id ) REFERENCES chemical ( id )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- The two tables replace them
ALTER TABLE medicine DROP COLUMN composition, DROP COLUMN purpose, DROP COLUMN mechanism ;
