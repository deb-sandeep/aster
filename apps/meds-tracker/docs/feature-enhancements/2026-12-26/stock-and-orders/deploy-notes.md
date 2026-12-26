# Stock and orders: deploy notes

> Format: see [Feature enhancements README](../../README.md)

1. **Release server core 1.4.0**, and use it instead of `1.4.0-SNAPSHOT` in the `pom.xml` of `meds-tracker-server`. A build for the server refuses snapshots.
2. **Deploy gateway 1.5.0 first.** Until then, mails of this application wait in their folder.
3. **Create the schema** `aster_meds_tracker` with `aster-create-db`, as for any new application.
4. **Add the schema to the external configuration of home-backup.** Otherwise it isn't backed up.
5. Admins can use it at once. Nobody else needs the role `manager`.
6. **Fill in the medicine information** with the skill `refresh-medicine-info`, once the medicines are entered.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Initial version |
| 2 | 2026-12-26 | Medicine information |
