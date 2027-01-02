# Speech to text

> Format: see [Feature enhancements README](../../README.md)

**Status:** built, in ai-hub 1.3.0

Somebody speaks, and the text appears while they do. The first use is a student with a tablet, who asks about a question without a keyboard. Programs can also send a
finished recording.

## Whisper as a gateway

- **A third type of gateway**, `WHISPER`, next to Ollama and OpenRouter. It calls `whisper-server` of whisper.cpp. So keys, limits, the live view, audit and fallbacks
  work as for every other request.
- **The type says what a model can do.** Each model of such a gateway writes speech down, and nothing else. There is no setting for it that could be wrong.
- **No mixing:** a root, or a model and its fallback, can't combine speech with other models. `SetupChecker` refuses it.
- **Usage** counts milliseconds of speech, in `audio_ms`, as there are no tokens.

## Live dictation

Whisper takes only finished recordings. "Live" means that the hub asks it again and again about what it has heard so far:

- **Every 0.7 seconds** the current part is written down again. These passes go to Whisper directly. They are neither queued nor in the audit.
- **Parts:** Whisper hears 30 seconds at a time. After 24 seconds, the text up to a pause is settled, and the next part begins there.
- **Settled and newest:** the page shows the newest words in grey, since later words can change them.
- **Silence isn't sent.** Whisper makes up sentences for it, such as "Thank you."
- **At the end, the whole recording becomes one ordinary job**, with its limits, tries and audit. Its text is the one that counts.
- **If the connection breaks**, what was said still becomes a job. Cancelling makes none.

The limits are 2 minutes for a dictation, and 20 at once.

## Why the browser talks to the hub directly

Sound that went through each application's own server would need a WebSocket there, which PHP doesn't have. The key must not be in the browser. So the application
gets a **ticket** with its key, and the page connects with that. A ticket works once, for 60 seconds, for one root.

Tickets come as the first message, not in the address, where logs would keep them. A page of any origin may connect, because nothing but the ticket counts: no
cookie is looked at.

## In the browser

`shared/dictation/aster-dictation.js` is plain JavaScript without libraries, so that any application can copy it. It reads the microphone with an audio worklet, changes
the rate to 16 kHz with a filter, and keeps what was said before the connection was ready. A `MediaRecorder` was no option: its pieces can't be read by themselves.

## Decisions

| Question | Decision |
|---|---|
| Which model? | Whisper large v3 turbo. It was better than a language model that also hears, and needs less than a second |
| Keep recordings? | Yes, like images. They show whether an error was in the speech or in the model. They can be pruned |
| Send the text on to a model at once? | No. Writing down and asking are two calls, so that the speaker can check the text |

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-02 | First version |
