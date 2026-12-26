# Mail service: API

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** implemented

## Summary

An API for systems at home to send a mail to the owner of Aster, and one for the admin pages.

## Endpoints

Under `/api/gateway`. All are new.

| Call | Access | Purpose |
|---|---|---|
| `POST /Mail` | key | Queues a mail |
| `GET /Admin/Mail?sender=&state=&from=&to=&text=&page=0&size=50` | admin | A page of mails. Every filter is optional |
| `GET /Admin/Mail/{id}` | admin | One mail, with text, attempts and names of attachments |
| `GET /Admin/Mail/{id}/Html` | admin | Its HTML, for a frame without scripts |
| `GET /Admin/Mail/{id}/Attachment/{number}` | admin | Downloads an attachment |
| `GET /Admin/Mail/Download?ids=7,8` | admin | An `.eml` file for one, a ZIP for several |
| `POST /Admin/Mail/Resend` | admin | `{ "ids": [ 7 ] }` |
| `POST /Admin/Mail/Delete` | admin | `{ "ids": [ 7, 8 ] }` |
| `GET`, `PUT /Admin/Mail/Settings` | admin | The settings. The password is only written, and `passwordSet` tells if there is one |
| `POST /Admin/Mail/Settings/Test` | admin | Sends a test mail with the settings in the request |
| `GET`, `POST /Admin/Mail/Key` | admin | Lists the keys, or creates one from a `name` |
| `DELETE /Admin/Mail/Key/{id}` | admin | Revokes a key |

`key` is a new kind of access, only for this call: the header `Authorization: Bearer <key>`.

## Request / response

`POST /Mail` takes a form (`multipart/form-data`), so that `curl` is enough:

```bash
curl --cacert aster-ca.crt https://aster.example.com/api/gateway/Mail \
     -H "Authorization: Bearer $ASTER_MAIL_KEY" \
     -F "subject=Disk check" \
     -F "text=All disks are fine." \
     -F "html=<report.html" \
     -F "inline=@usage.png" \
     -F "attachment=@report.pdf"
```

`<` makes `curl` send what is in the file as a field, and `@` sends the file itself.

| Field | Meaning |
|---|---|
| `subject` | Required. One line, up to 200 characters |
| `text`, `html` | At least one. Without `text`, it is made from the HTML |
| `inline` | An image inside the HTML, which names it as `cid:<file name>`. Letters, digits, `.`, `_` and `-`. Up to 50 files in all |
| `attachment` | A file |
| `id` | The sender's own ID for the mail, up to 100 characters. Asking again with it doesn't send twice |

There is no recipient: it is in the settings. The answer is 202, since the mail is saved but not yet sent:

```json
{ "data": { "id": 42, "state": "QUEUED" }, "executionResult": { "status": "OK" } }
```

| Status | Meaning |
|---|---|
| 400 | No subject, no content, or an image that is missing |
| 401 | No key, or one that is wrong or revoked |
| 413 | More than 15 MB |
| 429 | More than 30 mails in an hour, or too many wrong keys |
| 503 | The mail server isn't set up |

## Client migration notes

None.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Proposed |
| 2 | 2026-12-26 | Built |
