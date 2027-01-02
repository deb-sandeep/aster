# Speech to text: API

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** built, in ai-hub 1.3.0

## Summary

Calls for recordings and for live dictation. All are under `/ai/v1`, and need a key unless the table says otherwise.

| Call | Purpose |
|---|---|
| `POST /Transcribe` | Writes a recording down. A form with files |
| `POST /audio/transcriptions` | The same, in OpenAI's format |
| `POST /Dictation` | A ticket for one dictation |
| `/Dictation/Live` | WebSocket of a dictation. Needs a ticket, not a key |

## Transcribe

The form has `audio` and `root`, and optionally `hint`, `language`, `purpose`, `ref`, `id` and `fresh`. The answer is that of `Ask`. Up to 20 MB of WAV, MP3, MP4, Ogg,
FLAC or WebM, recognized from the first bytes.

OpenAI's form has `file`, `model` (the root), `prompt` (the hint), `language` and `response_format` (`json` or `text`).

## Dictation

The request is JSON with `root`, and optionally `hint`, `language`, `purpose`, `ref` and `id`. The answer:

```json
{ "ticket": "…", "validSeconds": 60, "maxSeconds": 120 }
```

Messages of the WebSocket, in order:

| From | Message | Meaning |
|---|---|---|
| Page | `{ "ticket": "…" }` | First of all, within 10 seconds |
| Hub | `{ "state": "ready" }` | Sound can come now |
| Page | Binary | Sound: 16 kHz, one channel, 16 bits, little-endian. Best a tenth of a second each, at most 64,000 bytes |
| Hub | `{ "state": "hears", "settled": "…", "newest": "…" }` | The text so far. `newest` can still change |
| Page | `{ "end": true }` | Nothing more comes. `{ "cancel": true }` forgets all instead |
| Hub | `{ "state": "done", "job": 1842, "text": "…" }` | The final text. There is no `job` if nothing was said |
| Hub | `{ "state": "failed", "reason": "…" }` | Instead of `done` |

The hub closes the connection after `done` and `failed`. If no sound comes for 10 seconds, it ends the dictation itself.

## Admin pages

- `POST /Control/Dictation/{app}`: a ticket for the page Try it, for operators.
- `audioMs` in attempts and in the lines of the usage report.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-02 | First version |
