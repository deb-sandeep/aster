# AI hub: API for callers

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** deployed

## Summary

What an application needs to use AI models through the hub: one address, a key, and the name of a root. The API of the admin pages isn't here. It follows with each
build step.

## Endpoints

Under `http://<server>/ai/v1` and `https://<server>/ai/v1`. All are new, and need a key.

| Call | Purpose |
|---|---|
| `POST /Ask` | Asks, and waits for the answer |
| `POST /Job` | Asks, and returns at once |
| `GET /Job/{id}?wait=30` | A job, with its result if it has ended. Waits for the end, for 60 seconds at most |
| `DELETE /Job/{id}` | Cancels a job that hasn't ended |
| `GET /Usage` | Own use today and this month, and what is left of the budget |
| `POST /chat/completions` | As `Ask`, in OpenAI's format |

The key is sent as `Authorization: Bearer <key>`. An application sees only its own jobs.

## Request / response

### Asking

`Ask` and `Job` take the same request. Only `root` and one of `prompt` and `messages` are required.

```json
{
  "root": "default",
  "messages": [
    { "role": "system", "text": "You name colours." },
    { "role": "user", "text": "Name this one.", "images": [ { "type": "image/png", "data": "<base64>" } ] }
  ],
  "schema": {
    "type": "object",
    "properties": { "name": { "type": "string" } },
    "required": [ "name" ],
    "additionalProperties": false
  },
  "when": "now",
  "purpose": "name-colour",
  "ref": "swatch-17",
  "id": "name-colour/swatch-17"
}
```

| Field | Default | Meaning |
|---|---|---|
| `root` | | The pool of models to start on |
| `prompt`, `images` | | Short for a single message of the user |
| `messages` | | A conversation. Roles are `system`, `user` and `assistant`. The last one is from the user |
| `schema` | | JSON schema for the reply. A reply that doesn't follow it counts as failed, and is tried again |
| `when` | `now` | `now`, `today` or `whenever`. `Ask` takes only `now` |
| `purpose` | | A short word for reports, up to 50 characters |
| `ref` | | The caller's reference, up to 100 characters, to find the job again |
| `id` | | The caller's own ID, up to 100 characters. The same one again returns the first job |
| `follows` | | ID of an earlier job that this one continues. Only a link: the hub adds nothing to the request |
| `notModel` | | `true`: not the model that answered the job in `follows` |
| `model` | | One model or alias, instead of the root's. Only if the application may do that |
| `fresh` | `false` | `true`: not from the cache |

### The answer

`Ask` answers with 200 and the job. So does `GET /Job/{id}`.

```json
{
  "data": {
    "id": 1842,
    "state": "DONE",
    "text": "{\"name\":\"Dusty teal\"}",
    "json": { "name": "Dusty teal" },
    "model": "local-large-model",
    "tier": "local",
    "attempts": 1,
    "fromCache": false,
    "tokens": { "in": 412, "cached": 0, "out": 9, "reasoning": 0 },
    "cost": 0,
    "elapsedMs": 2140
  },
  "executionResult": { "status": "OK" }
}
```

`json` is there only with a `schema`. `tokens` and `cost` are for all attempts together.

`POST /Job` answers with 202, the `id` and the state `WAITING`.

| State | Meaning |
|---|---|
| `WAITING` | For a model, also between attempts |
| `RUNNING` | A model is working on it |
| `DONE` | It has a result |
| `FAILED` | No model gave a usable reply. `failure` has the kind and a reason |
| `CANCELLED` | By the caller or an operator |

### Errors

| Status | Meaning | Try again? |
|---|---|---|
| 400 | The request isn't valid. The message names the field | No |
| 401 | No key, or one that is wrong or revoked | No |
| 403 | Not allowed: a key over HTTP that needs HTTPS, or a model that the application may not name | No |
| 404 | No such root, or no such job of this application | No |
| 413 | More than 20 MB | No |
| 429 | Too many jobs waiting, or too many wrong keys. `Retry-After` tells when | Later |
| 502 | `Ask` only: the job has `FAILED`. The body has the job | The hub already did |
| 503 | The hub can't work now, such as when its audit can't be written | Later |
| 504 | `Ask` only: no answer in 5 minutes. The body has the job's ID, and the job goes on | Ask for the job |

`GET /Job/{id}` answers 200 for a job in any state, also `FAILED`.

### The simplest caller

```bash
curl http://aster.example.com/ai/v1/Ask \
     -H "Authorization: Bearer $AI_HUB_KEY" \
     -H "Content-Type: application/json" \
     -d '{ "root": "default", "prompt": "Explain osmosis in two lines" }'
```

```php
$ch = curl_init( 'http://aster.example.com/ai/v1/Ask' ) ;
curl_setopt_array( $ch, [
    CURLOPT_RETURNTRANSFER => true,
    CURLOPT_TIMEOUT        => 310,
    CURLOPT_HTTPHEADER     => [ "Authorization: Bearer $key", 'Content-Type: application/json' ],
    CURLOPT_POSTFIELDS     => json_encode( [ 'root' => 'default', 'prompt' => $prompt ] )
] ) ;
$answer = json_decode( curl_exec( $ch ), true )[ 'data' ][ 'text' ] ;
```

A caller should wait longer than 5 minutes for `Ask`, so that it gets the hub's answer and not its own timeout. A page that somebody looks at is better off with
`Job`.

### OpenAI's format

`POST /chat/completions` takes `model` (the name of a root), `messages`, and `response_format` with a JSON schema. The answer and errors are in OpenAI's format too, and
the header `X-AI-Hub-Job` has the job's ID. `stream`, `tools` and `n` above 1 are refused with 400 for now. Settings that belong to the configuration, such as
`temperature` and `max_tokens`, are ignored.

## Client migration notes

None.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Proposed |
