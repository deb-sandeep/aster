# Mail service: deploy notes

> Format: see [Feature enhancements README](../../README.md)

- **Settings are taken over once**, at the first start: `aster.gateway.mail.to`, `.from`, `.public-url` and `spring.mail.*`. Check them in Admin > Mail > Settings
  and send a test mail. Then delete them from the external configuration, since a password there is no longer needed.
- `aster.gateway.mail.summary-cron` stays in the configuration.
- **New files:** `$ASTER_HOME/config/gateway/mail.key`, without which the password has to be entered again, and mails in `$ASTER_HOME/data/gateway/mail/`.
- **Order:** the gateway before the first application that uses `Mails`. Their mails would wait until then.
- **Rolling back** is safe as long as the old settings are still in the configuration: 1.4.0 needs them. Mails in the queue wait.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Initial version |
