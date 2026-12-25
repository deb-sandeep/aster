-- 1 is on the left. Only sections use it.
ALTER TABLE launchpad_setting ADD COLUMN column_no INT NOT NULL DEFAULT 1 ;
