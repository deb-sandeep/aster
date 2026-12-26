# Mail service: feature design

> Format: see [Feature enhancements README](../../README.md)

**Status:** implemented (gateway 1.5.0), not deployed

The gateway sends mails for applications and for other systems at home, and keeps each of them. See [api-changes.md](api-changes.md) for the API, and the
[record in core](../../../../../core/docs/feature-enhancements/2026-12-26/mail-service/api-changes.md) for what applications use.

| In scope | Later, or not at all |
|---|---|
| HTML and text, attachments, and images inside the text | Templates in the gateway: each sender makes its own HTML |
| Applications, and other systems with a key | Receiving mails |
| Settings, sent mails and keys in Admin | Several recipients |
| Alerts sent through the same queue | Showing whether a mail was read |

## Rules

- **Every mail goes to the one recipient in the settings.** A sender can't name another. So a stolen key can't send spam to strangers.
- **A mail is saved before it is sent.** Nothing is lost if the mail server or the internet is down.
- **Sent means that the mail server took it.** If it can't be delivered after that, the mail server reports it to the sender's mailbox, not to Aster.
- **Twice is better than never.** If the gateway stops in the middle of sending, it sends that mail again.

## Two ways in

| Who | How | Why |
|---|---|---|
| Aster's applications | A folder for each mail in `$ASTER_HOME/mail/<app-id>/`, written aside and renamed. Server core does it | As with alerts, it works while the gateway is down, and needs no key |
| Other systems at home | `POST /api/gateway/Mail` over HTTPS, with a key | They can't write files on the server |

Both end in the same queue. The sender's own ID for a mail prevents doubles: the same ID from the same sender again adds nothing.

Until the mail server is set up, the folders of applications wait, and the API answers 503.

## States

| State | Meaning | Next |
|---|---|---|
| `QUEUED` | Waits to be sent, or to be tried again | `SENDING` |
| `SENDING` | Being handed to the mail server | `SENT`, `QUEUED` or `FAILED`. At a start of the gateway: `QUEUED` |
| `SENT` | The mail server took it | |
| `FAILED` | Given up | Resend makes a new mail |

- **Mail server not reachable, or login refused:** tried again after 5 minutes, then at growing intervals up to an hour, for 3 days. Saving the settings tries at
  once.
- **Mail refused** by the mail server for good: `FAILED` at once.
- **Sending can be turned off.** Mails then stay queued, and also fail after 3 days, so turning it on doesn't send a pile of old news.
- If mails fail or have waited for an hour, the gateway raises an alert. It appears under the bell but is **never mailed**, since that couldn't work.

## Admin > Mail

A new entry in the menu of `app-admin`, with a tile on the launchpad like the other admin pages. Three pages, linked in the toolbar.

### Mails

```
Mail                                         [Settings] [Keys]
[ all senders v ] [ all states v ] [ from ] [ to ] [ search subject ]

[ ]  Sent            From           Subject                      Size    State
[x]  1 Jan, 08:00    Sample         Report for December          12 KB   Sent
[x]  31 Dec, 21:14   nas (key)      Disk check                   48 KB   Failed   
[ ]  31 Dec, 20:02   Gateway        Alert: Job tidy failed        2 KB   Sent

2 selected   [Resend] [Download] [Delete]                        1 2 3 >
```

Opening one shows its times, attempts and last error, the mail itself, and its attachments, with the same three actions.

| Action | Behaviour |
|---|---|
| Resend | Queues a copy to the recipient of today, linked to the original. The original stays as it was |
| Download | One mail as an `.eml` file, which mail programs open. Several as a ZIP |
| Delete | After a confirmation. Removes the mail and its content for good. Not possible while it is being sent |

Deleting, resending, and changes to settings and keys are recorded in **Admin > History**, with the user and for a mail its subject. So the record of what an
admin did outlives the mail.

### Settings

| Setting | Notes |
|---|---|
| Send mails | On or off |
| Mail server, port, security | `STARTTLS` or `TLS`. No plain connections |
| Login, password | The password is never shown again, only that there is one |
| Sender's name and address | The address is only needed if the login isn't one |
| Recipient | One address |
| Address of Aster | For links in mails, such as `https://aster.example.com` |
| Alerts by mail | On or off. The time of the daily summary stays in the configuration |
| Keep mails for | 365 days by default. 0 keeps them for good |

- **Send test mail** uses what is on the page, saved or not, and shows the mail server's own answer if it fails.
- Changing the server, port or login needs the password again. Otherwise the saved one could be sent to somebody else's server.

### Keys

A list with name, creation and last use, and buttons to create and revoke. Each system gets its own key, so that one can be revoked without breaking others. A key
is shown once, when it is created.

## Security

| Danger | Answer |
|---|---|
| The database is in backups, and is copied to development machines | The mail password is encrypted (AES-GCM). Its key is in `$ASTER_HOME/config/gateway/mail.key`, which the gateway creates, readable only by the owner. Neither is any use alone |
| A copy of the database makes a development gateway send real mails | `aster.gateway.mail.delivery=false` in the development profile: mails are recorded as sent, but go nowhere. The missing key file is the second barrier |
| Stolen database | Of keys for systems, only hashes are kept |
| Guessing keys | 32 random bytes, and wrong ones are slowed down per address, like logins |
| A system that runs wild | 30 mails an hour for each sender. The API then answers 429, and folders of applications wait |
| HTML of a mail that attacks the admin who looks at it | Shown in a frame without scripts, forms or anything from the internet. Attachments are only downloaded, never opened in the page |
| Line breaks in a subject that add headers | Removed |

A mail has at most 15 MB of content. Encoding adds more than a third, and many mail servers stop at 25 MB.

## Alerts

`AlertMailer` still decides what is mailed and when, but puts its mail into the queue instead of sending it.

- **Alerts still have only titles and a link.** Their details may contain anything, such as paths and error messages. A sender of other mails decides
  what goes into them.
- An alert counts as mailed once its mail is queued, in the same transaction.

## Data

The complete mail is a file, and the database has what lists and searches need.

| Table | Main columns |
|---|---|
| `mail` | `id`, `sender_kind` (`GATEWAY`, `APP`, `KEY`), `sender`, `sender_mail_id`, `subject`, `recipient`, `size_bytes`, `attachments`, `state`, `attempts`, `next_attempt_at`, `last_error`, `resend_of`, `created_at`, `sent_at`. Unique: the first three after `id` |
| `mail_key` | `id`, `name` (unique), `key_hash` (unique), `created_at`, `last_used_at`, `revoked_at` |
| `mail_setting` | One row with the settings. `password_encrypted` |

- **Files:** `$ASTER_HOME/data/gateway/mail/<year-month>/<id>.eml`. Download and resend then use exactly what was sent. Sender and recipient are filled in when it
  goes out.
- `data/` isn't in a backup. If it is lost, the list remains, and the mails themselves are in the recipient's mailbox.
- A nightly clean-up deletes what is older than the setting, and files without a row.

| Considered | Why not |
|---|---|
| Content and attachments in the database | Every nightly backup would grow by them |
| Settings only in the external configuration, as today | No page, and each change needs a restart |
| One key for all systems | It can't be revoked for one, and nobody knows who sent what |

**Existing settings** (`spring.mail.*`, `aster.gateway.mail.to`, `.from` and `.public-url`) are taken over once, at the first start. After that only the page counts,
and they can be deleted from the external configuration.

## Code

| Part | Content |
|---|---|
| `service/mail/MailService` | Queues, resends, deletes, searches |
| `service/mail/MailInbox` | Takes in the folders of applications |
| `service/mail/MailSender` | Sends the queue, one after the other |
| `service/mail/MailSettings`, `SecretBox` | Settings, and encryption of the password |
| `service/mail/MailKeys` | Keys of other systems |
| `endpoints/rest/mail`, `endpoints/rest/admin/mail` | The two parts of the API |
| `app-admin`, `features/mail` | The pages |

**The API reads its form itself**, in `MailForm`. Spring could do it, but only with a setting for the whole gateway, which would also read uploads on their way to
applications. The key is checked before the form is read.

Updated with it: sections 4, 5 and 9 of `design.md`, and `contract.md` and `architecture.md` in Admin > Docs.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Draft |
| 2 | 2026-12-26 | Built. The form is read without Spring, and the sender can have an address of its own |
