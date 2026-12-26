-- Of one pack, in rupees. NULL if nobody has entered it
ALTER TABLE medicine ADD COLUMN pack_price DECIMAL(10,2) ;

-- As it was when the order was placed
ALTER TABLE purchase_item ADD COLUMN pack_price DECIMAL(10,2) ;
