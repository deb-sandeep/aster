-- Of the whole order. Orders from before had none, and those not placed yet begin with the usual one
ALTER TABLE purchase_order ADD COLUMN discount_percent INT NOT NULL DEFAULT 0 ;

UPDATE purchase_order SET discount_percent = 10 WHERE state = 'DRAFT' ;
