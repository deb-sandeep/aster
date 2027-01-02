# Calling the hub

This part describes the programming interface of the hub. It is intended for developers of applications.

## Address and key

This topic lists the addresses of the hub, the authentication method, and the available calls.

| Address | Use |
|---|---|
| `http://<server>/ai/v1/…` | The simplest option. The program needs only the key. The key and the content are not encrypted on the network |
| `https://<server>/ai/v1/…` | For sensitive data. The connection is encrypted. The program must trust the certificate authority of Aster |
| `http://localhost/ai/v1/…` | For programs that run on the server itself |

Each request must contain the key in a header: `Authorization: Bearer <key>`. Store the key in the configuration of the program. Do not store it in the source code.

| Call | Description |
|---|---|
| `POST /Ask` | Sends a request and waits for the answer |
| `POST /Job` | Submits a background job and returns its ID immediately |
| `GET /Job/{id}?wait=30` | Returns the state of a job, and its result if it has ended. The call waits up to the given number of seconds for the job to end. The maximum is 60 |
| `DELETE /Job/{id}` | Cancels a job |
| `POST /Transcribe` | Converts a recording to text. See [Speech](#speech) |
| `POST /Dictation` | Returns a ticket for a live dictation. See [Live dictation](#live-dictation) |
| `GET /Usage` | Returns the usage of the application and its remaining budget |
| `POST /chat/completions` | Same function as `Ask`, in the [OpenAI format](#openai-format) |
| `POST /audio/transcriptions` | Same function as `Transcribe`, in the OpenAI format |

## Sending a request

The call `Ask` is the simplest way to use the hub. The program sends one request and receives the answer in the response.

Request:

```bash
curl http://aster.example.com/ai/v1/Ask \
     -H "Authorization: Bearer $AI_HUB_KEY" \
     -H "Content-Type: application/json" \
     -d '{ "root": "default", "prompt": "Explain osmosis in two lines" }'
```

Response:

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

The field `data.text` contains the answer.

The page of each [:bi-key: application](/applications) contains this example with the address of your server. It also contains examples for PHP and Java.

`Ask` waits for a maximum of 5 minutes. **Set the timeout of your program to more than 5 minutes.** Otherwise the program can stop waiting before the hub responds.

## Fields of a request

This topic describes all fields of a request. The field `root` is required. Either `prompt` or `messages` is also required.

| Field | Description |
|---|---|
| `root` | The name of a [root](pages.md#roots) of the application |
| `prompt` | The text of the request |
| `images` | A list of images. Each has the form `{ "type": "image/png", "data": "<Base64>" }`. The formats PNG, JPEG, WebP and GIF are supported |
| `messages` | A conversation, as an alternative to `prompt`. Each message has a `role` and a `text`, and can have `images`. The last message must have the role `user` |
| `schema` | A JSON schema that the reply must follow |
| `when` | The urgency: `now`, `today` or `whenever`. See [Urgency of a request](routing.md#urgency-of-a-request) |
| `purpose` | A short description of the task, for reports. The maximum length is 50 characters |
| `ref` | A reference that the program defines. You can use it to find the job in the audit. The maximum length is 100 characters |
| `id` | An ID that the program assigns to the job. If the program sends the same ID again, the hub returns the existing job. This prevents duplicate costs |
| `follows`, `notModel` | See [Follow-up requests](#follow-up-requests) |
| `model` | The name of a specific model or alias. The application needs permission to use this field |
| `fresh` | If the value is `true`, the hub does not use the cache |

- The hub rejects requests that contain unknown fields. This helps you to detect spelling errors.
- The maximum size of a request is 20 MB. The Base64 encoding increases the size of an image by one third.
- The hub does not reduce the size of images. Smaller images are processed faster and cost less. Reduce large images in your program before you send them.

## Replies as JSON

A program often needs structured data instead of text. In this case, send a JSON schema with the request.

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

The field `data.json` of the response contains the structured result.

The hub checks every reply against the schema. If a reply does not follow the schema, the attempt fails and the hub tries again. Therefore, a program never receives a result that
does not follow the schema.

- Keep the schema small.
- List all necessary fields in `required`.
- Explain the meaning of the fields in the prompt. The schema defines only their structure.

## Background jobs

A background job is suitable for long tasks and for large numbers of requests. The program does not need to keep a connection open.

1. Send `POST /Job` with the same fields as for `Ask`. The hub responds with the status 202 and the `id` of the job.
2. Send `GET /Job/{id}?wait=30`. Repeat this call until the `state` is `DONE`, `FAILED` or `CANCELLED`.

| State | Meaning |
|---|---|
| `WAITING` | The job is waiting for a model. This state also occurs between two attempts |
| `RUNNING` | A model is processing the job |
| `DONE` | The job has a result |
| `FAILED` | No model returned a valid reply. The field `failure` contains the reason |
| `CANCELLED` | The application or an operator cancelled the job |

- Background jobs are kept when the hub is restarted.
- Results remain available until an operator prunes them.
- We recommend that the program assigns its own `id` to each job. After a program failure, it can then send the same job again safely. The hub does not process the job twice.

## Follow-up requests

An answer can be formally valid, but unsuitable for the application. The application can then send a follow-up request.

Send a new job, and enter the ID of the first job in the field `follows`. To receive the answer from a different model, also send `"notModel": true`. The hub then uses the next
model of the root, or the fallback for bad replies.

The field `follows` only links the two jobs in the audit. The hub does not add any content from the first job. The new request must contain all information that the model needs.

## OpenAI format

Many libraries and tools support the interface of OpenAI. They can use the hub without changes to their code. Change only the following settings.

| Setting of the library | Value |
|---|---|
| Base URL | `http://<server>/ai/v1` |
| API key | The key of the application |
| Model | The name of a **root** |

- The field `response_format` with a JSON schema has the same function as `schema`.
- Images must be included in the request as data URLs. The hub does not download images from the internet.
- The hub rejects requests with `stream`, with `tools`, or with a value of `n` above 1.
- The hub ignores `temperature`, `max_tokens` and similar fields. You configure these values for the application in the hub.

## Speech

The hub converts speech to text in two ways. The application needs a root that starts on a [speech model](pages.md#speech-models).

| Situation | Use |
|---|---|
| A person speaks and wants to see the text immediately | [Live dictation](#live-dictation) |
| The program already has a recording | [Recordings](#recordings) |

In both cases, the hub stores the recording and the text in the audit.

### Recordings

The call `Transcribe` sends a recording and waits for its text.

```bash
curl http://aster.example.com/ai/v1/Transcribe \
     -H "Authorization: Bearer $AI_HUB_KEY" \
     -F "root=dictation" \
     -F "hint=moles, stoichiometry, sp3" \
     -F "audio=@question.m4a"
```

The response has the same structure as for `Ask`. The field `data.text` contains the text.

| Field | Description |
|---|---|
| `audio` | The recording. The formats WAV, MP3, MP4 (M4A), Ogg, FLAC and WebM are supported. The maximum size is 20 MB |
| `root` | The name of a root that starts on a speech model |
| `hint` | Optional. Words that probably occur, such as technical terms and names. The model then recognizes them more reliably |
| `language` | Optional. The language of the speech as a code with two letters, for example `en` |
| `purpose`, `ref`, `id`, `fresh` | Optional. They have the same meaning as in the [fields of a request](#fields-of-a-request) |

A speech model can write a short text such as "Thank you." for a recording that contains only silence.

### Live dictation

In a live dictation, the browser sends the sound directly to the hub while the person is speaking. The hub returns the text at the same time.

The key of the application must never be in the browser. Therefore, the browser uses a ticket. A ticket is valid for one dictation, and must be used within 60 seconds.

1. The page asks its own server for a ticket.
2. The server of the application sends `POST /Dictation` with its key. It returns the `ticket` from the response to the page.
3. The page connects to the hub with the ticket, and sends the sound of the microphone.
4. The hub sends the text. At the end, it sends the final text and the ID of the job.

The request for a ticket:

```bash
curl http://localhost/ai/v1/Dictation \
     -H "Authorization: Bearer $AI_HUB_KEY" \
     -H "Content-Type: application/json" \
     -d '{ "root": "dictation", "hint": "moles, stoichiometry, sp3", "purpose": "question" }'
```

The fields `hint`, `language`, `purpose`, `ref` and `id` are optional.

The file `aster-dictation.js` performs all steps in the browser. It does not require a library. Copy it from the source code of the hub, from the folder `shared/dictation`. Example:

```javascript
var dictation = new AsterDictation( {
    url:       'wss://aster.example.com/ai/v1/Dictation/Live',
    getTicket: function() { return askMyServerForTicket() ; },
    onText:    function( settled, newest ) { show( settled, newest ) ; },
    onDone:    function( text, job ) { use( text ) ; },
    onFailed:  function( reason ) { showError( reason ) ; }
} ) ;
```

Call `dictation.start()` directly when the user selects a button. Call `dictation.stop()` to finish, and `dictation.cancel()` to discard the dictation. Create a new object for each dictation.

- **The page must use HTTPS.** Browsers do not permit the use of the microphone on other pages. The only exception is `localhost`.
- **The device must trust the certificate of Aster**, because the browser connects to the hub over HTTPS.
- The text in `newest` can still change. Display it in a lighter color.
- A dictation can take up to 2 minutes. Up to 20 dictations can take place at the same time.

## Error codes

This topic lists the status codes of the hub. The field `executionResult.message` contains a detailed message.

| Status | Meaning | Repeat the request |
|---|---|---|
| 400 | The request is not valid. The message names the field | No |
| 401 | The key is missing, incorrect or revoked | No |
| 403 | The request is not permitted. The application is switched off, must use HTTPS, or must not name a model | No |
| 404 | The root does not exist, or the job does not belong to this application | No |
| 413 | The request is larger than 20 MB | No |
| 429 | Too many jobs are waiting, or too many incorrect keys were sent | Yes, after the number of seconds in the header `Retry-After` |
| 502 | No model returned a valid answer, or the job was cancelled | No. The hub has already made all permitted attempts |
| 503 | The hub is temporarily unavailable. It is restarting, or cannot store audit data | Yes, after a short time |
| 504 | There was no answer within 5 minutes. The job continues | No. Request the result with the `id` of the job |
