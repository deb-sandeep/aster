-- Null for a link by itself. GROUP is a reserved word.
ALTER TABLE external_link ADD COLUMN group_name VARCHAR(40) ;
