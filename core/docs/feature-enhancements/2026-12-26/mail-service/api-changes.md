# Mail service: contract and server core

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** implemented in server core 1.4.0, not released yet

The design is in the [gateway's record](../../../../../gateway/docs/feature-enhancements/2026-12-26/mail-service/feature-design.md).

## Summary

An application can send a mail to the owner of Aster. It needs no mail server, address or password.

## Public surface

**Contract:** an application may leave mails in `$ASTER_HOME/mail/<id>/`, one folder for each, with `mail.json` and the files that it names. The folder is written as
`<name>.tmp` and then renamed to `<name>.mail`. The gateway takes them in by name order and deletes them. One that isn't valid is renamed to `.bad`.

```json
{
  "id": "monthly-report/2027-01",
  "subject": "Report for January",
  "text": "...",
  "html": "<h1>Report</h1><img src='cid:chart.png'>",
  "inline": [ "chart.png" ],
  "attachments": [ "report.pdf" ],
  "link": "board/reports",
  "at": "2027-01-31T02:30:00.120Z"
}
```

Required are `id`, `subject`, `at`, and `text` or `html`. The gateway adds `link`, a page of the application, below the text with its full address.

**Server core:**

| New | Purpose |
|---|---|
| `Mails` | A bean with `send( Mail )` |
| `Mail` | Subject, text, HTML, images, attachments and link |

Unlike `Alerts.raise`, `send` throws if the mail can't be written. Somebody waits for a mail, so the job that sends it must fail visibly.

## Usage

```java
mails.send( Mail.of( "monthly-report/2027-01", "Report for January" )
                .withHtml( html ).withAttachment( "report.pdf", bytes )
                .withLink( "board/reports" ) ) ;
```

The same ID again is not sent twice, so a job can safely run again.

| Use | For |
|---|---|
| `Alerts` | A problem that begins and ends. It is counted, resolved, and mailed without details |
| `Mails` | Something to read or do, with its whole content |

## Client migration notes

None.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Proposed |
| 2 | 2026-12-26 | Built |
