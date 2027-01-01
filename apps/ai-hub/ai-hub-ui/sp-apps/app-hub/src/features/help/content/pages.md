# The pages

What each page shows, what its options mean, and how to use it.

## :bi-activity: Live

What the hub is doing at this moment. The page updates by itself, several times a second if needed.

[:bi-activity: Open Live](/live)

![The page Live, with requests in flight, waiting and ended](screenshots/live.png)

| Part | Shows |
|---|---|
| **The line at the top** | "Live" while connected. "Connecting…" means that what you see may be old. The page connects again by itself |
| **The numbers** | Jobs in flight and waiting, jobs that ended in the last minute, and what paid models cost today |
| **The chart** | Requests to models in each minute of the last hour, by tier. Point at a column for its numbers, with the failed ones |
| **Gateways and models** | What each one is doing. See [States of a model](#states-of-a-model) |
| **In flight** | Jobs that a model is working on, and for how long |
| **Waiting** | Jobs without a model yet: which one they wait for, and why it can't take them. The first 50 |
| **Traffic** | The last 40 jobs that ended. Under the model is the way a job took, if it needed more than one attempt |

- **Choose an application** at the top to see only its jobs. The numbers, the chart and the models still count all.
- :bi-pause-fill: **Pause** stops the display, not the hub. Use it to read something before it moves away. :bi-play-fill: **Go on** returns to the present.
- **Click an application's name** in a list to open that job in the audit.
- Prompts and replies are never on this page.

### States of a model

What the column State says, and what it means for waiting jobs.

![The table Gateways and models on Live: one is busy, and one is held back](screenshots/live-models.png)

| State | Meaning |
|---|---|
| **Ready** | Free, and nothing to do |
| **Working** | It answers, and could take more |
| **Busy** | It has as many requests as it may have at the same time. Jobs wait for it. They don't go to a fallback |
| **Held until 14:32** | It can't be used until then, for the reason given. Jobs go to its fallbacks |
| **Passed through to its fallback** | An operator sends its jobs elsewhere |
| **Off** | Switched off on Gateways and models |

- **In flight** "1 / 3" means one request now, and three at most.
- **Today** counts requests since midnight UTC, because providers count that way.
- **Average** is the time of its successful answers since the hub was started. Recent ones count more.

The gateway's own line has a state too. If it is held, so are all its models.

### Intervening

The buttons for operators on Live, and when to use each.

![The lists In flight and Waiting, with their buttons](screenshots/live-jobs.png)

| Button | Does | Use it when |
|---|---|---|
| **Pass through** | Sends the model's jobs to its fallbacks until you press **Use again**, also after a restart. What it works on is finished | You need the Studio for something else, or a model gives poor answers today |
| **Release** | Ends a hold at once | You have repaired the cause: the server runs again, or the credit is topped up |
| **Terminate** | Breaks off one attempt. The job goes on as after a timeout: another try, or a fallback | A request hangs |
| **Cancel** | Ends a waiting job for good. Its application is told that it was cancelled | Nobody needs the answer any more |

- **Pass through and Off are different.** With pass through, a job whose model has no fallback waits. If you switch a model off, such a job fails.
- **Release can't lift a daily limit** that you have set in the hub. Raise the limit instead.
- To stop a job in flight for good, terminate the attempt, and cancel the job while it waits for its next one.

Every use of these buttons is recorded under [Settings](#settings).

## :bi-chat-dots: Try it

Asks a question as if an application had asked it, and shows the way to the answer. For operators.

[:bi-chat-dots: Open Try it](/try)

1. Choose the **application** and the **root**. Its routing, permissions and budget apply.
2. Add **images** if you like: PNG, JPEG, WebP or GIF.
3. Write the **prompt**.
4. To test a structured reply, paste a **JSON schema**.
5. Press **Ask**.

![Try it, with an answer that took three attempts](screenshots/try.png)

Below the answer are the model, the time, the cost, and a link to the job in the audit. **How it got there** lists every attempt, with the reason that its model was
chosen. The [reasons](routing.md#reasons-for-a-choice) are explained in their own topic.

- **It is a real request.** It counts in the application's limits and budget, and a paid model costs money.
- It is recorded with the purpose `try-it`, so you can tell it apart in reports.
- It never uses an answer from the [cache](routing.md#answers-from-the-cache).
- An application that is switched off can't be tried.

To test a fallback, press **Pass through** for the first model on Live, ask here, and press **Use again** afterwards.

## :bi-list-check: Audit

Every job that the hub was ever given, with all its attempts.

[:bi-list-check: Open the audit](/audit)

It answers questions such as: what did JoveNotes ask yesterday, why did this request fail, which model gave that answer?

### Finding a job

The filters of the audit, which can be combined.

![The list of jobs, with the filters above it](screenshots/audit.png)

| Filter | Finds |
|---|---|
| **Application** | Jobs of one application. The list has those seen on this page so far. Press **Earlier ones** if one is missing |
| **State** | Waiting, running, done, failed or cancelled |
| **Tier** | Jobs whose last model was local, free or paid |
| **Purpose**, **Reference** | What the program sent as `purpose` and `ref`. Both must match exactly |
| **Model** | The last model of a job, by its full name on Gateways and models |
| **From**, **To** | Days on which the jobs were asked. The last day counts in full |

A text filter works when you leave the field or press Enter. The newest jobs come first, 100 at a time.

**Attempts** is 0 for an answer from the cache. **Took** is the whole time, with waiting.

### Reading a job

What the page of one job shows. Click a job's number to open it.

![The page of a job that two attempts on a local model couldn't answer, and a paid one could](screenshots/audit-job.png)

- **At the top:** who asked, for what, when, and with which result. **Follows** leads to the earlier job that this one continues.
- **Attempts:** each model that was asked, why it was chosen, and its outcome, time, tokens and cost. "Estimated" means that the gateway didn't report the cost,
  so it was calculated from the price.
- **Content**, for auditors: the exact request, what was sent to each model, what came back, and what the application got.

**Download all as ZIP** saves the same files with the images, for analysis elsewhere.

- Opening the content is recorded, with your name.
- Keys are never stored, so they can't be seen here.
- After [pruning](#pruning), a job says so instead of showing its content.

## :bi-bar-chart: Usage and cost

How much was used, what it cost, and why.

[:bi-bar-chart: Open Usage and cost](/usage)

Choose a period and, if you like, one application. It starts with the last 30 days.

![Usage and cost for 30 days](screenshots/usage.png)

| Number | Meaning |
|---|---|
| **Paid** | Cost of the paid models |
| **Requests to models** | Attempts, not jobs. A job with a retry counts twice |
| **Tokens** | Sent and received together |
| **Answers from the cache** | Jobs that no model had to answer |
| **Saved** | What local, free and cached answers would have cost with the paid model that is chosen in [Settings](#settings). An estimate |

The last two are shown only for all applications together. Below the chart are totals by application, by purpose and by model. **Failed** counts failed attempts, also
if the job had an answer in the end.

Days on this page are those of the server's time zone.

### Why did we pay

The table that shows where money can be saved: every use of a paid model, by its reason.

![Two reasons for paying: bad replies, and a daily limit](screenshots/usage-why.png)

| Reason | What you can do |
|---|---|
| in its root | The root starts on a paid model. Put a local or free one first |
| after … failed: bad reply | The cheaper model isn't good enough for this task. Improve the prompt, simplify the schema, or accept the cost |
| after … failed: timeout | Give the model more seconds, or a smaller task |
| after … failed: reply cut off | Raise "Tokens of a reply, at most" for the model |
| instead of …, held back: not reachable | The local server was down |
| instead of …, held back: daily limit | The free models were used up. Programs that can wait should ask with [when](routing.md#now-today-or-whenever) |
| asked for by the caller | The program named the model itself |

## :bi-cpu: Gateways and models

What can be used at all, for every application. For operators.

[:bi-cpu: Open Gateways and models](/models)

![Gateways, models and aliases](screenshots/models.png)

Changes count at once, without a restart. Requests in flight finish as they began.

### Gateways

Where models are hosted. Each has a name, which can't be changed later.

![The form of a gateway](screenshots/models-gateway.png)

| Option | Meaning |
|---|---|
| **Type** | Ollama or OpenRouter. They are spoken to differently |
| **Address** | `http://localhost:11434` for Ollama on this server. For OpenRouter, `https://openrouter.ai/api/v1` |
| **In use** | Off: none of its models is used |
| **In the cloud** | Tick it if requests leave the house. All its models then count as free or paid, never as local. **It protects private data**, so check it twice |
| **Requests at the same time** | For all its models together. On the Studio, leave room for programs that don't use the hub |
| **Requests per minute** | Spread evenly over the minute |
| **Requests per day, in UTC** | After that, its models are held back until midnight UTC |
| **Seconds to wait for a connection** | After that, the gateway counts as not reachable |
| **Seconds to hold it back after that** | How long its jobs go elsewhere before it is tried again |

- **Test** asks the gateway for its list of models, without using one. Open the list to copy a name.
- **Key** stores the gateway's own key, encrypted. It is never shown again. Saving an empty field removes it.
- A test can succeed although a key is wrong, because a gateway may show its list to everybody. Use [Try it](#try-it) to be sure.
- **Remove** works only when no model uses the gateway.

### Models

The models that applications can be given.

![The form of a model](screenshots/models-model.png)

| Option | Meaning |
|---|---|
| **Name** | What applications and these pages call it. It can't be changed later |
| **Gateway** | Where it runs |
| **Its name at the gateway** | Exactly as in the gateway's test, such as `qwen:latest`. Empty if it is the same as the name |
| **Short name for these pages** | Shown on Live |
| **In use** | Off: no application can use it |
| **Runs in the cloud, although its gateway is local** | For models that Ollama passes on to its maker's servers |
| **Can read images** | A request with images goes only to models that have this |
| **Can be held to a JSON schema** | The gateway forces the reply into the schema. Without it, the hub only checks the reply |
| **Context, in tokens** | How much the model can take in at once. For Ollama only: if it is empty, the server's own limit counts, and **longer prompts are cut without a word** |
| **Price** | Dollars for a million tokens in and out. It decides the [tier](routing.md#tiers), and is used if the gateway doesn't report the cost |
| **Limits** | As for a gateway, for this model alone. The stricter one counts |

**Switch a model off rather than remove it** if you may need it again. Either way, its history stays in the audit.

### Aliases

A name that stays when the model behind it is replaced.

With an alias `local-large`, you change one line here to move every application to a new model. Applications can use an alias wherever they name a model. It always
stands for a model, never for another alias.

### Changes that break applications

What happens when you remove or switch off something that is in use.

The hub checks every change before it saves it. If a root of an application would have no usable model left, or would name one that no longer exists, a dialog lists the problems.

![The question before a change that breaks an application](screenshots/models-breaks.png)

- **Cancel**, and repair the routing of those applications first. That is the safe way.
- **Save all the same** makes the change anyway. Jobs that no model is left for then fail, and the application shows "Its routing has problems".

### Versions, JSON and export

Three tools at the top of the page, which the page of an application has too.

![The versions, each with its author and what was changed](screenshots/models-versions.png)

- :bi-clock-history: **Versions** lists every change, with its time and author. **Restore** makes an old one the newest. It is checked like any other change, so
  it can be refused if something it needs is gone.
- :bi-braces: **Edit as JSON** shows the whole configuration as text, for large changes. A misspelt option is refused, and the message names its place.
- :bi-download: **Export** saves it as a file, to keep a copy. To import one, paste it into **Edit as JSON**.

Keys aren't part of versions or exports. What an application may do isn't either: only its roots and models are.

"Somebody has changed this in the meantime" means that your page is older than the last change. Load it again and repeat yours.

## :bi-key: Applications

Who may use the hub, and how their requests are routed. For operators.

[:bi-key: Open Applications](/applications)

![The list of applications, with their budgets](screenshots/applications.png)

The list shows each application, its tiers and roots, and what it has spent. "Its routing has problems" means that some requests will fail. Open the application to
see why.

The page of an application has all that belongs to it: its limits, roots, models and keys, and examples for calling it.

![The page of an application](screenshots/application.png)

**Switch off** refuses its new requests at once. Its waiting jobs stay until you switch it on again. An application can't be deleted or renamed, so that the history stays clear.

### What an application may do

The limits that an operator sets. Its routing can't go beyond them.

![The form with the limits of an application](screenshots/application-bounds.png)

| Option | Meaning | At first |
|---|---|---|
| :tier-local: **Local models** | Nothing leaves the house | Yes |
| :tier-free: **Free cloud models** | They cost nothing, but the provider may keep what it is sent | Yes |
| :tier-paid: **Paid cloud models** | They also need a budget, and a place in the routing | No |
| **Dollars a day**, **Dollars a month** | The [budget](routing.md#budgets). Both must be above 0 before a paid model is used | 0 |
| **Refuse its key on the address without encryption** | The program must use HTTPS. If it ever sends the key over HTTP, the request is refused, and an alert asks you to replace the key | No |
| **It may name a model itself, instead of a root** | The program can send `model`. Only for programs that compare models | No |
| **Jobs that may wait at the same time** | Further ones are refused with status 429. It stops a program that runs wild | 100 |

A new application needs a local or free model to begin with. For one that should use only paid models, add it with local ones first, then change its models and roots.

### Roots

The names that the application asks for. Each says on which models a job starts.

![The form of a root](screenshots/application-root.png)

| Option | Meaning |
|---|---|
| **Name** | What the program sends as `root`. It can't be changed later |
| **Models it starts on** | They share the work: whichever is free takes the next job. It isn't an order of preference |
| **Never use a cloud model, not even as a fallback** | A safeguard for a single task, if the application may otherwise use the cloud |
| **Hours to answer the same request from the cache** | See [Answers from the cache](routing.md#answers-from-the-cache). 0 for never |

- **For "first this one, then that one"**, start on one model, and name the other as its [fallback](#fallbacks).
- A request with images needs a root that starts on a model that can read them. Otherwise it is refused, also if a fallback could.
- Remove a root only when no program uses it: its requests are refused, and its waiting jobs fail.

### Models of an application

Which models the application uses, and how. A model must be here before a root or a fallback can name it.

![The form of a model that an application uses](screenshots/application-model.png)

| Option | Meaning |
|---|---|
| **In use** | Off: this application doesn't use it, others still can |
| **Requests at the same time** | This application's share of the model |
| **Seconds to wait for a reply** | For the complete reply, up to 3600. Long answers and reasoning need more |
| **Further tries on this model** | After a failure, before its fallbacks. 1 means two tries in all |
| **Tokens of a reply, at most** | It limits the cost. A reply that reaches it counts as cut off, and fails |
| **Let it reason first** | Better for hard questions. Slower, and the reasoning is paid for too |
| **How much** | Low, medium or high. Only OpenRouter regards it, and only if reasoning is on |
| **Hold it to the schema** | Only if the model can. Without it, the model never sees the schema, so **the prompt must describe the format** |
| **Ask the provider to cache the beginning of the prompt** | Cheaper if many requests begin with the same long message. Only for OpenRouter, and only if the model supports it |
| **Temperature** and the other sampling options | Lower is more predictable, higher more varied. Leave them empty unless you have a reason |
| **Limits for this application** | Requests per minute and per day, besides those of the model |

### Fallbacks

Where a job goes when a model has failed for good or can't be used. They are at the bottom of the same dialog.

Each kind of failure can have a list of its own. **Any failure without its own list** covers the rest, and is often the only one you need.

![The lists of fallbacks in the form](screenshots/application-fallbacks.png)

| Kind | When |
|---|---|
| **Rate limit per minute**, **Daily limit** | The provider refuses more requests, or a limit of the hub is reached |
| **Not reachable** | The gateway doesn't answer |
| **Server error**, **Timeout** | The model fails, or takes too long |
| **Bad reply** | It is empty or refused, or doesn't follow the schema |
| **Reply cut off** | It reached its longest length. Without a list, that for bad replies counts |
| **Budget spent** | For paid models: where jobs go when the money is gone |
| **Passed through by an operator** | After **Pass through** on Live |

- **The order counts.** The second model gets a job only if the first can't be used. Use the arrow to move one forward.
- **Put local and free models before paid ones.**
- Without any list, a job fails when its tries are used up, and waits while the model is held back.

An example: a job starts on a local model. For **Bad reply**, name a strong paid model, because another small one would fail too. For all else, name a free one.

### Keys

What a program shows to prove who it is.

![A new key, shown this one time](screenshots/application-key.png)

- **Make a key** shows it once. The hub stores only a fingerprint, so a lost key can't be recovered. Make a new one.
- **Two keys** can be valid at the same time, so you can replace one without a break: make the second, put it into the program, check
  "Last used", and revoke the first.
- **Revoke** works at once, and can't be undone.
- A key can only ask questions as its application, and see that application's own jobs and use.

Replace a key if it was sent over an open network, was in a file that others can read, or was in a public repository.

## :bi-hdd: Storage

How much space the audit takes, how long there is enough, and how to make some.

[:bi-hdd: Open Storage](/storage)

![The page Storage](screenshots/storage.png)

| Number | Meaning |
|---|---|
| **Used by the audit** | Requests, replies and images |
| **Free on the disk** | Other programs use the same disk |
| **Growth per day** | On average over the last 30 days. Known after 3 days |
| **Until sending stops** | If it goes on like this, including what other programs take |

Below are the sizes by kind, application and month. An image is stored once, however often it is sent, so images are only in the first table.

**Nothing is deleted by itself.** When the space falls below the limit in [Settings](#settings), the hub stops sending, and jobs wait. Alerts come long before.

### Pruning

Deletes old jobs from the audit. For operators. It can't be undone.

![What pruning a month would free](screenshots/storage-prune.png)

1. Choose the **period** and the **application**. Both days are included.
2. Decide on **Also what reports need**, as explained below.
3. Press **Show what it frees**. Nothing is deleted yet.
4. Press **Prune…**, and confirm.

It runs in the background, and you can leave the page. **Stop** ends it early. What is gone by then stays gone.

| | Without "Also what reports need" | With it |
|---|---|---|
| Prompts, replies and images | Deleted | Deleted |
| The job in the audit list, with its attempts | Stays | Deleted |
| Requests, tokens and costs in Usage | Stay | Stay, as totals for each day |
| "Why did we pay?" and the number of cached answers | Stay | Lost for this period |

- **The first way is nearly always enough**, because the content takes most of the space.
- Jobs that haven't ended are never deleted.
- An image goes only when no remaining job uses it.
- The traffic files aren't in any backup. Download what you want to keep.

## :bi-clock-history: Jobs

The hub's own scheduled tasks. Not to be confused with the jobs of applications. For operators.

[:bi-clock-history: Open Jobs](/jobs)

![The page Jobs, with its one task and its last runs](screenshots/jobs.png)

There is one, `storage`. Every night it notes how much space the audit takes, for the forecast, and compares the files with the database. Its remark says
whether they agree.

- **Run now** starts it at once.
- The list below shows earlier runs. Click a remark for its details.
- **Delete selected** and **Delete all found** clear the history of runs, nothing else.

## :bi-sliders: Settings

The values for the whole hub, and a record of what people did. For operators.

[:bi-sliders: Open Settings](/settings)

A change is saved when you leave the field, and counts at once.

![The settings, and what people did](screenshots/settings.png)

| Setting | At first | Effect |
|---|---|---|
| **Sending stops when less than this is free** | 10 GB | Protects the disk. Jobs wait until there is space |
| **Warn when less than this is free** | 50 GB | An alert |
| **Warn when space lasts for fewer days than this** | 30 | An alert |
| **Report an error when space lasts for fewer days than this** | 7 | The same alert, mailed at once |
| **Hours before midnight UTC from which a job for 'today' may use paid models** | 2 | See [Now, today or whenever](routing.md#now-today-or-whenever) |
| **Warn when a job for 'now' has waited for this many minutes** | 10 | An alert |
| **Paid model whose price is used to estimate what was saved** | None | The number "Saved" in [Usage and cost](#usage-and-cost) |

**What people did** lists the last 300 changes: configuration, keys, pruning, buttons on Live, and who opened the content of a job.
