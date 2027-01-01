# Calling the hub

What a program sends, and what it gets back. For whoever writes the program.

## Address and key

Where to send requests, and how to show the key.

| Address | For |
|---|---|
| `http://<server>/ai/v1/…` | The simplest: needs only the key. Key and content cross the home network unencrypted |
| `https://<server>/ai/v1/…` | Sensitive data. The program must trust Aster's certificate authority |
| `http://localhost/ai/v1/…` | Programs on the server itself |

The key goes into a header: `Authorization: Bearer <key>`. Keep it in the program's configuration, never in its code.

| Call | Does |
|---|---|
| `POST /Ask` | Asks, and waits for the answer |
| `POST /Job` | Asks, and returns at once with the job's ID |
| `GET /Job/{id}?wait=30` | A job, with its result if it has ended. Waits up to that many seconds, 60 at most |
| `DELETE /Job/{id}` | Cancels a job |
| `GET /Usage` | The application's own use, and what is left of its budget |
| `POST /chat/completions` | As `Ask`, in [OpenAI's format](#openais-format) |

## Asking a question

The simplest way: one request, and the answer comes back in it.

```bash
curl http://aster.example.com/ai/v1/Ask \
     -H "Authorization: Bearer $AI_HUB_KEY" \
     -H "Content-Type: application/json" \
     -d '{ "root": "default", "prompt": "Explain osmosis in two lines" }'
```

```json
{
  "data": {
    "id": 1842,
    "state": "DONE",
    "text": "Osmosis is the movement of water…",
    "model": "local-large",
    "tier": "local",
    "attempts": 1,
    "fromCache": false,
    "tokens": { "in": 21, "cached": 0, "out": 38, "reasoning": 0 },
    "cost": 0,
    "elapsedMs": 2140
  },
  "executionResult": { "status": "OK" }
}
```

The answer is in `data.text`. The page of each [:bi-key: application](/applications) has this example with the real address, also for PHP and Java.

`Ask` waits for 5 minutes at most. **Let the program wait a little longer than that**, so that it gets the hub's answer and not a timeout of its own.

## Fields of a request

Everything a request can have. Only `root` and either `prompt` or `messages` are needed.

| Field | Meaning |
|---|---|
| `root` | The name of a [root](pages.md#roots) of this application |
| `prompt` | The question, as one text |
| `images` | A list of `{ "type": "image/png", "data": "<Base64>" }`. Also JPEG, WebP and GIF |
| `messages` | Instead of `prompt`: a conversation. Each has a `role`, a `text`, and maybe `images`. The last one is from the `user` |
| `schema` | A JSON schema that the reply must follow |
| `when` | `now`, `today` or `whenever`. See [Now, today or whenever](routing.md#now-today-or-whenever) |
| `purpose` | A short word for reports, up to 50 characters |
| `ref` | The program's own reference, up to 100 characters, to find the job in the audit |
| `id` | The program's own ID for the job. Sending the same one again returns the first job, so nothing is paid twice |
| `follows`, `notModel` | See [Asking again](#asking-again) |
| `model` | A certain model or alias. Only if the application may do that |
| `fresh` | `true` to avoid the cache |

- An unknown field is refused, so that a misspelt one is noticed.
- A whole request may have 20 MB. Base64 makes images a third larger.
- Images aren't scaled down. Smaller ones are faster and cheaper, so scale them in the program.

## Replies as JSON

How to get data that a program can use, instead of text.

```json
{
  "root": "default",
  "prompt": "Name this colour: #4f8a8b",
  "schema": {
    "type": "object",
    "properties": { "name": { "type": "string" } },
    "required": [ "name" ],
    "additionalProperties": false
  }
}
```

The parsed result is in `data.json`. The hub checks it, so a program never gets a reply that doesn't follow the schema: such a reply counts as failed, and is tried again.

- Keep schemas small. Name every field that is needed in `required`.
- Describe in the prompt what the fields mean. The schema only says what they look like.

## Background jobs

For long work, for batches, and for pages that somebody looks at.

1. `POST /Job` with the same fields as for `Ask`. The answer has the status 202 and the job's `id`.
2. `GET /Job/{id}?wait=30` until `state` is `DONE`, `FAILED` or `CANCELLED`.

| State | Meaning |
|---|---|
| `WAITING` | For a model, also between attempts |
| `RUNNING` | A model is working on it |
| `DONE` | It has a result |
| `FAILED` | No model gave a usable reply. `failure` says why |
| `CANCELLED` | By the program or an operator |

- Jobs survive a restart of the hub.
- Results stay until somebody prunes them.
- With an `id` of its own, a program can send a job again after a crash, without knowing whether the first one arrived.

## Asking again

When the answer follows the schema, but the program doesn't like it.

Send a new job with the ID of the first in `follows`. With `"notModel": true`, another model answers: the next of the root, or the fallback for bad replies.

`follows` is only a link, which the audit shows. The hub adds nothing from the first job, so send everything that the model needs.

## OpenAI's format

For libraries and tools that already speak it: only the address, the key and the model have to be changed.

| Setting of the library | Value |
|---|---|
| Base URL | `http://<server>/ai/v1` |
| API key | The application's key |
| Model | The name of a **root** |

- `response_format` with a JSON schema works as `schema` does.
- Images must be data URLs. The hub loads nothing from the web.
- `stream`, `tools` and `n` above 1 are refused.
- `temperature`, `max_tokens` and the like are ignored, because they belong to the application's configuration in the hub.

## Errors

What each status means, and whether to try again. The message is in `executionResult.message`.

| Status | Meaning | Try again |
|---|---|---|
| 400 | Something in the request is wrong. The message names the field | No |
| 401 | No key, or a wrong or revoked one | No |
| 403 | Not allowed: the application is switched off, must use HTTPS, or may not name a model | No |
| 404 | No such root, or no such job of this application | No |
| 413 | More than 20 MB | No |
| 429 | Too many jobs waiting, or too many wrong keys | After the seconds in `Retry-After` |
| 502 | No model gave a usable answer, or the job was cancelled | The hub already did |
| 503 | The hub can't work now: it is restarting, or can't store its audit | After a while |
| 504 | No answer in 5 minutes. The job goes on | No. Ask for the job by its `id` |
