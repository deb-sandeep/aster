# AI hub: feature design

> Format: see [Feature enhancements README](../../README.md)

**Status:** approved. Deployed as 1.0.0. The API is in [api-changes.md](api-changes.md)

Every application at home that needs an AI model asks the hub. The hub picks the model, keeps to limits and budgets, and records everything. This gives one place
to control AI use, and to spend fewer paid tokens.

| In scope | Later | Not at all |
|---|---|---|
| Text, images, and replies that follow a JSON schema | Streaming replies, tool calls, embeddings | Running agents: an application runs its own tools |
| Ollama and OpenRouter | Other kinds of gateway | Access from outside the home network |
| Calls that wait, and background jobs | Replaying paid requests on a local model, to compare | Moving the tools that have a hub of their own |
| Audit, costs, budgets, alerts, live dashboard | | |

It is a new design. It takes the configuration pattern and the routing rules of an earlier Java library, because they have proven themselves, but not its code
structure or API.

## Identity

| Field | Value |
|---|---|
| ID, port, schema | `ai-hub`, 9104, `aster_ai_hub` |
| Launchpad | Tiles "AI Hub" and "AI Hub Live", in the section "Aster Services" |
| Roles | `viewer`: dashboard and reports, without content. `auditor`: also prompts and replies. Changes are for admins of Aster, by the role `operator` |

## Concepts

| Concept | Meaning |
|---|---|
| **Gateway** | Where models are hosted: an Ollama server, or OpenRouter. Not to be confused with Aster's own gateway |
| **Model** | One model on one gateway, with a name of its own |
| **Alias** | A name that outlives a model, such as `local-large`. Moving every application to a new model is then one change |
| **Tier** | `local`, `free` or `paid`. From the gateway and the model's price |
| **Application** | A caller, with a key, bounds and a configuration |
| **Root** | A named pool of models that a request may start on. Callers name a root, not a model |
| **Job** | One request of an application, until it has a result |
| **Attempt** | One request of a job to one model |

## Two levels of configuration

### Central

Only an `operator` changes it.

| Part | Settings |
|---|---|
| Gateway | Type, address, key, on or off, connect timeout, cooldown, most requests at the same time, requests per minute and per day, local or cloud |
| Model | Gateway, ID sent to it, shown name, on or off, limits, most requests at the same time, context size, price per million tokens, what it supports (images, schema) |
| Alias | Name and model |
| Application | Name, key, **bounds** |

The bounds of an application:

| Bound | Default |
|---|---|
| Tiers it may use | **Local and free.** Paid ones only if an operator allows them |
| Models it may use | All of its tiers. Can be narrowed to a list |
| Budget for a day and a month, in dollars | 0. Needed as well before a paid model is used |
| May name a model itself | No |
| Only HTTPS | No |

**Free models are in the cloud**, and their providers may keep what they are sent, or train on it. So an application with private data gets only the tier `local`.
The page for a new application says so next to the choice.

### Application

How its requests are routed, **within the bounds**.

| Part | Settings |
|---|---|
| Root | Its models, local only or not, how long answers are cached |
| Model, for this application | On or off, its share of parallel requests, timeout, retries, reasoning, output limit, sampler, schema on or off, prompt caching, its own limits, fallbacks |

- **Edited in the hub's pages.** It can be exported and imported as JSON, in the style of the `*.ai.json` files of the library, to keep a copy or start another
  application from it.
- **A key can't change any configuration.** So a stolen key can't widen what it may do.
- New applications start with one root, `default`: local models first, then OpenRouter's free ones.

### Rules for both

- **Checked before it applies**, and refused with the exact place of the problem: unknown models, a fallback that isn't allowed, a root without a usable model.
- **Every change is a new version**, with user and time. An older one can be restored. Each job records the versions that it ran with, so that its route can be
  explained later.
- **Live without a restart.** Requests in flight finish with what they began with.
- **The stricter limit wins**, central or the application's.
- A central change that makes a root unusable shows which applications it affects, before it is saved.
- Ollama can also offer models that run in its maker's cloud. Such a model is marked as cloud, although its gateway is local.

## Calling the hub

| Address | For |
|---|---|
| `http://<server>/ai/v1/...` | Any caller. Needs only the key |
| `https://<server>/ai/v1/...` | The same, for sensitive data. The caller must trust Aster's certificate authority |

The key goes into the header `Authorization: Bearer <key>`.

| Request | Does |
|---|---|
| `POST /ai/v1/Ask` | Waits for the answer |
| `POST /ai/v1/Job` | Returns an ID at once |
| `GET /ai/v1/Job/{id}?wait=30` | State and result. Waits up to that many seconds for the end |
| `DELETE /ai/v1/Job/{id}` | Cancels it |
| `GET /ai/v1/Usage` | Own use and remaining budget |
| `POST /ai/v1/chat/completions` | The same as `Ask`, in the format of OpenAI, with the root as the model. For existing libraries |

```json
{
  "root": "flashcards",
  "prompt": "Explain osmosis in two lines",
  "when": "now",
  "purpose": "explain-term",
  "ref": "card-1842"
}
```

| Field | Notes |
|---|---|
| `root` | Required |
| `prompt` or `messages` | One text, or a conversation with roles `system`, `user` and `assistant` |
| `images` | Base64 with a media type |
| `schema` | JSON schema for the reply |
| `when` | `now`, `today` or `whenever`. See [Saving paid tokens](#saving-paid-tokens) |
| `purpose`, `ref` | The caller's own words, for reports and for finding a job again |
| `follows`, `notModel` | An earlier job that this one continues, and that another model should answer |
| `fresh` | Don't answer from the cache |
| `id` | The caller's own ID for the job. Asking again with it gives the same job, and never pays twice |

The answer has the text, or the parsed JSON if there was a schema, the model, tier, tokens, cost, whether it came from the cache, and the job's ID.

- **If an application doesn't like a reply**, it sends a new job with `follows`. The hub never waits for a verdict.
- **A caller that gives up waiting** loses nothing: the job goes on and is recorded. `DELETE` cancels one that nobody needs any more.

## Routing

### Choosing a model

A model is chosen **as late as possible**: when one is free and may send, it takes the next job that may run on it. So a slow model takes less of the work by
itself. Among jobs, `now` comes before `today`, and `today` before `whenever`. Applications take turns, so a batch of one doesn't block another.

### When an attempt fails

| Kind | Typical cause | Uses a retry |
|---|---|---|
| `rateLimitedRPM`, `rateLimitedRPD` | Too many requests in a minute, or a day | No |
| `unreachable` | The gateway doesn't answer | No |
| `serverError`, `timeout` | | Yes |
| `badReply`, `truncated` | Empty, refused, doesn't match the schema, or cut off | Yes |
| `other` | The request was refused. Without retries if it can't succeed | Yes |

A retry after a `serverError` waits a little, and longer each time.

After its retries, a job goes to the models of the fallback for that kind, or else of `default`. Each model is used up once for a job, so circles end.

**Busy isn't held back.** A later model in a list takes a job only while all before it are held back, never because they are busy. Otherwise paid models would take
every overflow. A model is held back by:

- a limit that is reached, or a provider that asks to wait
- its gateway being unreachable. It then gets one request at a time until one is answered
- **a spent budget**, with its own kind `budget`
- an operator, with `passthrough`

Keeping an even pace under a limit per minute isn't being held back.

### After a restart

Jobs are in the database, so waiting ones go on. An attempt that was cut off is recorded as `INTERRUPTED`, and the job is tried again. That can pay twice for one
answer, which is better than losing it.

## Saving paid tokens

| Lever | How |
|---|---|
| Local first | Roots begin with local models. Paid ones are fallbacks |
| Pay only for failures | Cheap models try first, and the schema decides whether the reply will do |
| Wait instead of pay | `today` may wait until midnight UTC, and `whenever` without limit, for a local or free model. Only `now` moves on to a paid one at once |
| Cache | The same request to the same root gets the stored answer, for as long as the root says. Off by default |
| Limits | On output and reasoning, for each model of an application |
| The provider's prompt cache | Fixed parts of a prompt first, marked where the model supports it |
| Budgets | A spent one holds back paid models. Local and free ones go on |

- `today` uses a paid model near the end of the day, if the fallbacks allow one. `whenever` never does.
- **A budget can be passed by a little**, by the requests in flight when it runs out. Their cost is known only afterwards.
- Cost is what the gateway reports, or else tokens × price.

## Audit

**Everything is stored, and nothing is ever deleted by itself.** The database answers questions, and the files hold the evidence.

| | Database | Files |
|---|---|---|
| Holds | One row for each job, and one for each attempt | The exact bytes sent and received |
| Used for | Lists, reports, costs, finding things | Analysis, comparing models, disputes, replays |
| Place | `aster_ai_hub` | `$ASTER_HOME/data/ai-hub/traffic/` |

```
traffic/
├── 2027-01/
│   └── 05/
│       └── <application>/
│           ├── 143105-123-j1842.request.json          what the application asked
│           ├── 143105-123-j1842.a1.sent.json          what went to the model
│           ├── 143105-123-j1842.a1.received.json      its answer or error, unchanged
│           └── 143105-123-j1842.result.json           what the application got, and why
└── images/
    └── 3f/3fa9c1....png                               each image once, named by its SHA-256
```

- **Every attempt is stored**, also failed, refused, aborted and interrupted ones. So are answers from the cache, as jobs without an attempt.
- **The request is stored before it is sent**, so a crash leaves a trace of it.
- **Nothing is changed**, only images are replaced by their hash, and put back when a request is shown or exported. The names sort by time.
- **Keys are never stored**, neither those of applications nor those of gateways.
- **Reasoning, token counts, limits in the headers and the provider's name** are kept as they came.
- **Files can be read without the hub.** They are plain JSON, for scripts and notebooks.
- **No storing, no sending.** If the files or the database can't be written, the hub stops sending and raises an alert. Otherwise there would be traffic that
  nobody can look up. That also happens when free space falls below 10 GB, a setting. Jobs wait meanwhile, and go on by themselves afterwards.

### Storage

A page of the admin console, so that space is made long before sending has to stop.

```
Audit storage                                                   [Prune...]
 Used 84 GB      Free 412 GB      Growing 1.9 GB a day (last 30 days)
 Sending stops at 10 GB free: in about 7 months

 BY APPLICATION              BY MONTH                 BY KIND
 Flashcards     51 GB        2027-03    31 GB         Images        62 GB
 Finance        22 GB        2027-02    29 GB         Replies       14 GB
 Palette        11 GB        2027-01    24 GB         Requests       8 GB
```

- **The forecast** takes the growth of the last 30 days. It counts everything on the disk, since other programs use it too.
- **Two warnings in advance:** less than 30 days left, or less than 50 GB free, whichever comes first. Both are settings. They are mailed in the daily summary, with
  a link to this page. At 7 days it becomes an `ERROR`, which is mailed at once.
- Sizes come from the database, and a nightly job compares them with the files. It reports files without a row, and rows without files.

### Pruning

Only by hand, by an `operator`, on the same page.

| Action | Effect |
|---|---|
| Prune files | For a period, and for one application or all. Rows stay, marked as pruned, so reports don't change |
| Prune files and rows | The same, and the rows are replaced by daily totals. Costs stay right |

It first shows how much will go, and asks for a confirmation. An image goes only if no remaining request uses it. Each pruning is recorded, with user and time.
It runs in the background, a day's folder at a time, and can be cancelled.

**The files aren't in a backup.** They are useful, but not critical. The rows are, as in every schema.

## Live dashboard

A page of its own, for a screen that stays open.

```
AI Hub · Live        ● connected            [All applications v]  [Pause]
 In flight 4   Waiting 11   Last minute 23   Failed 1   Paid today $0.42

 GATEWAYS AND MODELS
 Studio       ok                    3 / 3
   Local large      busy            3 / 3   12 waiting   8.3 s average
 OpenRouter   ok                    1
   Free vision      held until 14:32        "provider busy"
   Small $          working         1 / 3    2.1 s average

 IN FLIGHT                             WAITING
 Flashcards  explain   Local large 6 s  Finance    news     for Local large 40 s
 Palette     names     Small $     2 s  Flashcards quiz     for Local large 12 s

 TRAFFIC
 14:31:07  Flashcards  explain   Local large   OK    4.1 s   812 tokens
 14:31:05  Palette     names     Small $       OK    2.0 s   $0.0031
             Local large timed out → Free vision held → Small
```

- **Traffic** shows each job as it ends, with the way it took. A click opens it in the audit.
- **Paid models are marked** everywhere. A chart shows requests per minute by tier.
- **For operators:** terminate a request, pass a model's jobs through to its fallback, turn off a model or an application. These are normal API calls and are
  recorded.

### The WebSocket

The page listens on `/Live`. Each message is the whole state that the page shows: a few KB, sent when something has changed. That replaced numbered events, since a page
that gets everything can't drift from the truth.

| Point | Rule |
|---|---|
| The connection breaks | The page connects again and has everything at once |
| Many changes | Four messages a second at most |
| Nothing happens | A message every 10 seconds, as a sign of life |
| Running times | Counted in the browser |
| A slow browser | Is disconnected. It never holds up the hub |
| Content | **No prompts or replies**, only names, states and numbers |
| Messages over 64 KB | Aster's gateway refuses them by default. Long queues are cut, with their total |
| Logout | Doesn't close a WebSocket in Aster. So the hub ends each one after 5 minutes, and the page connects again if the login is still good |

It is the first application with a WebSocket. The stand-in for the gateway in development has to learn to pass them on.

## Other pages

| Page | Content |
|---|---|
| Gateways and models | The central configuration, with a connection test, and a list of what a gateway offers to add from |
| Applications | Bounds, key, routing, versions, import and export. Examples for `curl`, PHP and Java |
| Try it | Sends a request as an application, and explains which model was chosen and why |
| Audit | Finds jobs by application, root, purpose, reference, model, outcome and time. Opens one with all attempts and raw traffic. Exports as ZIP. Storage and pruning |
| Usage | Requests, tokens and cost by application, root, purpose, model and day |

**The main report is "Why did we pay?"**: paid requests by reason, such as local model down, bad reply, too slow, or a root that begins with a paid model. Each
points to another remedy. **Saved** is an estimate: local, free and cached answers at the price of a paid model that an operator chooses.

## Alerts

Raised through Aster, which shows and mails them.

| Alert | Severity |
|---|---|
| The audit can't be written, and sending has stopped | `CRITICAL` |
| Gateway not reachable, key refused, or credit used up | `ERROR` |
| Budget spent | `ERROR` |
| The audit has less than 7 days left | `ERROR` |
| The audit has less than 30 days or 50 GB left | `WARNING` |
| Budget at 80%, many failures of a model, jobs waiting for too long | `WARNING` |
| Daily limit of a model reached | `INFO` |

Each ends by itself when its cause does.

## Security

| Danger | Answer |
|---|---|
| HTTP can be read by other devices in the network | Accepted for simple callers. A key works only for the hub, within its bounds, and can be revoked. "Only HTTPS" refuses a key that comes over HTTP, and raises an alert, since it has then been exposed |
| The HTTP address as a way around Aster's login | Caddy forwards only `/ai/v1/`. Everything else still leads to HTTPS |
| Stolen database | Only hashes of applications' keys. Those of gateways are encrypted, with a key outside the database, as for the mail password |
| Guessing keys | 32 random bytes, and wrong ones are slowed down per address |
| Private data goes to a cloud model | An application or a root can be limited to local models. The hub checks each attempt just before it is sent |
| Content of the audit | Only for the role `auditor`. Opening it is recorded. Shown as text, never as HTML |
| A caller that runs wild | Limits, budget and a longest queue for each application. Requests up to 20 MB |

**Two exceptions to Aster's rules**, to be added to `design.md` and `contract.md`: plain HTTP for one path, and an application that checks keys itself.

## Data

| Table | Main columns |
|---|---|
| `client_app` | `id`, `name` (unique), `enabled`, bounds |
| `client_key` | `id`, `app_id`, `key_hash` (unique), `created_at`, `last_used_at`, `revoked_at`. Two at a time, so that a key can be replaced without a break |
| `setup_version` | `id`, `app_id` (0 for the central one), `content` (JSON in `LONGTEXT`), `created_by`, `created_at`, `note`. The latest of each is in force |
| `gateway_secret` | Encrypted keys of gateways. Not in the versions, so that restoring one never brings back an old key |
| `ai_job` | `id`, `app_id`, `caller_id` (unique with `app_id`), `root`, `purpose`, `ref`, `due`, `state`, `follows_id`, `from_cache`, `request_hash`, `central_version_id`, `app_version_id`, `created_at`, `started_at`, `ended_at`, `failure_kind`, `traffic_path`, `request_bytes`, `reply_bytes`, `pruned_at` |
| `ai_attempt` | `id`, `job_id`, `number`, `model`, `model_id`, `gateway`, `tier`, `reason`, `outcome`, `failure_kind`, `failure`, `started_at`, `elapsed_ms`, tokens (in, cached, out, reasoning), `cost`, `cost_source` |
| `usage_day` | Totals by day, application, root, purpose and model |
| `model_hold` | What is held back, why and until when. Survives a restart |
| `audit_image`, `ai_job_image` | `hash`, `bytes`, `media_type`, `first_used_at`, and which jobs use it |
| `storage_sample` | Used and free space of each day, for the forecast |
| `hub_event` | What people did: settings, keys, pruning, opening content |

- **Names are copied into jobs and attempts**, so that later changes don't rewrite the past.
- **Content isn't in the database**: every nightly backup would grow by it.
- The cache has no table: it finds the last good job with the same `request_hash`, and reads its result. What was pruned isn't cached.

## Code

| Part | Content |
|---|---|
| `service/setup` | Both levels, keys, checks, versions. Gives the scheduler one unchangeable set at a time |
| `service/routing` | Which model may take which job. Plain Java without database or clock, for thorough tests |
| `service/schedule` | Starts attempts, on virtual threads instead of fixed ones for each model. Holds, budgets, and the state for the live page |
| `service/limit` | Limits per minute and day |
| `service/provider` | Ollama and OpenRouter |
| `service/audit` | Files, rows, sizes and forecast, pruning |
| `service/ask` | Checks requests and replies, the cache, answers |
| `endpoints/live` | The WebSocket |
| `endpoints/rest/v1` | The API for callers, and the check of keys |

**Nothing slow happens while the scheduler decides:** no files, no database, no network. The library wrote files under its only lock, which a service can't afford.

## Build order

| Step | Result |
|---|---|
| 1 | A walking skeleton: key, HTTP address, one Ollama model, `Ask`, **full audit**. Proves Caddy, WebSocket and network access on the server |
| 2 | OpenRouter, both levels of configuration with their pages, routing with all failure kinds, background jobs |
| 3 | Live dashboard and audit pages, with storage and pruning |
| 4 | Budgets, cache, `when`, usage reports, alerts |
| 5 | The OpenAI format, examples, and the first real application |

The audit comes first, so that no request is ever missing from it.

## Open

| Question | Assumed |
|---|---|
| Does Aster's gateway pass on `Authorization`, and whether a request came over HTTP? | Yes. To be proven in step 1 |
| Tools that don't use the hub share the Ollama server and the OpenRouter account | The hub gets its own OpenRouter key, and fewer parallel requests than the server can take |

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Draft |
| 2 | 2027-01-01 | Approved. Local and free models by default, a storage page with a forecast and pruning, and no backup of the traffic files |
| 3 | 2027-01-01 | As built: whole states instead of events, versions instead of tables for the configuration, a pause before retries. Images aren't scaled down |
| 4 | 2027-01-01 | Tables are as wide as their content instead of the page, and related ones are next to each other. ai-hub 1.1.0 |
