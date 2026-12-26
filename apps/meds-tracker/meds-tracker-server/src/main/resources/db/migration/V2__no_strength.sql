-- The brand name tells the strength. What was entered separately moves into the name
UPDATE medicine
   SET name = LEFT( CONCAT( name, ' ', strength ), 100 )
 WHERE strength IS NOT NULL AND LOCATE( strength, name ) = 0 ;

ALTER TABLE medicine DROP COLUMN strength ;
