# Pages of the hub

This part describes each page of the hub: its purpose, its options, and how to use it.

## Sorting and filtering tables

You can sort and filter the tables on the pages of the hub with the controls in the column headers.

![The list of jobs, with an open filter](screenshots/table-filter.png)

To sort a table, select the name of a column:

1. The first click sorts the rows in ascending order. An arrow that points up appears next to the name.
2. The second click sorts the rows in descending order. The arrow points down.
3. The third click restores the original order.

Only one column can be sorted at a time. Empty values always come last.

To filter a table, perform these steps:

1. Select the symbol :bi-funnel: next to the name of the column. A small window opens.
2. Enter the values that you want to see. The table is updated immediately.
3. To close the window, press Enter or select any place outside it.

The type of the filter depends on the column:

| Column contains | Filter |
|---|---|
| **Text** | Enter a part of the text. Uppercase and lowercase letters are treated as equal |
| **A few fixed values**, such as a state | Select one or more values. If you select no value, the table shows all rows |
| **Numbers** | Enter the lowest value, the highest value, or both. The window shows the unit, such as seconds |
| **Dates** | Enter the first day, the last day, or both. Both days are included |

You can filter several columns at the same time. The table then shows only the rows that match all filters. The symbol :bi-funnel-fill: marks each column that has an active filter.
To remove a filter, open it and select **Clear**.

Note the following:

- The hub does not store the order or the filters. When you leave the page, they are reset.
- On the page Live, the order and the filters remain active while new data arrives. Models always stay below their gateway.
- On the page Usage and cost, the filters of a table do not change the chart or the key figures.
- On the pages [Audit](#audit) and [Jobs](#jobs), sorting and filtering include all entries, not only the entries that are displayed.

## :bi-activity: Live

The page Live shows the current activity of the hub. It is updated automatically.

[:bi-activity: Open Live](/live)

![The page Live, with requests in flight, waiting and ended](screenshots/live.png)

| Section | Content |
|---|---|
| **Connection** | The text "Live" means that the page is connected to the hub. The text "Connecting…" means that the connection was lost. The information can then be out of date. The page reconnects automatically |
| **Key figures** | The number of jobs in flight, the number of waiting jobs, the number of jobs that ended in the last minute, and the cost of paid models today |
| **Chart** | The number of requests per minute during the last hour, by tier. Move the pointer over a column to see the exact numbers and the number of failed requests |
| **Gateways and models** | The state of each gateway and model. See [States of a model](#states-of-a-model) |
| **In flight** | The jobs that a model is processing, and the elapsed time |
| **Waiting** | The jobs that are waiting for a model. The list shows the model and the reason. It contains a maximum of 50 jobs |
| **Traffic** | The last 40 jobs that ended. If a job required several attempts, the line below the model shows all of them |

You can use the page as follows:

- **Filter by application.** Select an application at the top of the page. The lists then show only the jobs of this application. The key figures, the chart and the models still include all applications.
- **Pause the display.** Select :bi-pause-fill: **Pause** to stop the updates of the page. The hub continues to work. Select :bi-play-fill: **Go on** to resume the updates.
- **Open a job.** Select the name of the application in a list. The page of the job opens in the audit.

For privacy reasons, this page does not show prompts or replies.

### States of a model

The column State shows whether a model is available, and how the hub treats the jobs that need it.

![The table Gateways and models on Live: one is busy, and one is held back](screenshots/live-models.png)

| State | Meaning |
|---|---|
| **Ready** | The model is available and has no requests |
| **Working** | The model is processing requests, and can accept more |
| **Busy** | The model has reached its maximum number of parallel requests. Further jobs wait for it. They do not go to a fallback |
| **Held until …** | The hub does not use the model until the time shown. The text also gives the reason. Jobs go to the fallbacks of the model |
| **Passed through to its fallback** | An operator has redirected the jobs of this model to its fallbacks |
| **Off** | The model is switched off on the page Gateways and models |

The topic [Busy and held-back models](routing.md#busy-and-held-back-models) explains the difference between these two states.

The other columns have the following meaning:

- **In flight** shows the number of current requests. If there is a limit, the maximum follows. For example, "1 / 3" means one current request and a maximum of three.
- **Waiting** shows the number of jobs that are waiting for the model.
- **Average** shows the average duration of successful requests since the hub was started. Recent requests have more weight.
- **Today** shows the number of requests since midnight UTC.

A gateway also has a state. If a gateway is held back, none of its models can be used.

### Operator actions

Operators can control models and jobs on the page Live. This topic describes the buttons.

![The lists In flight and Waiting, with their buttons](screenshots/live-jobs.png)

| Button | Effect | Typical use |
|---|---|---|
| **Pass through** | The hub sends the jobs of this model to its fallbacks. Requests that are in progress are completed. The setting remains active after a restart, until you select **Use again** | You need the capacity of the server for another purpose |
| **Release** | The hub stops holding the model back, and uses it again immediately | You have solved the problem. For example, you have started the server or added credit |
| **Terminate** | The hub stops the current attempt. The job continues as after a timeout, with another try or a fallback | A request does not finish |
| **Cancel** | The hub ends a waiting job permanently. The application receives the information that the job was cancelled | The answer is no longer needed |

- **Pass through is different from switching a model off.** With **Pass through**, a job waits if the model has no fallback. If you switch the model off, such a job fails.
- **Release does not remove a daily limit** that is configured in the hub. To continue, increase the limit.
- **To stop a job in flight permanently**, first select **Terminate**. Then select **Cancel** while the job is waiting for its next attempt.

The hub records each use of these buttons. The record is displayed on the page [Settings](#settings).

## :bi-cpu: Gateways and models

On this page, operators define the gateways and models that are available to all applications.

[:bi-cpu: Open Gateways and models](/models)

![Gateways, models and aliases](screenshots/models.png)

To add a gateway, a model or an alias, select :bi-plus-circle: next to the heading of the table. You need a gateway before you can add a model, and a model before you can
add an alias.

The table **Models** shows the gateway and the aliases of each model. To see all models of one gateway together, sort or filter the column **Gateway**.

Rows with a grey background are not in use:

- A gateway or a model with the state **Off**.
- A model with the state **Gateway off**. The model is switched on, but its gateway is switched off.
- An alias that refers to such a model.

To hide these rows, select :bi-eye-slash: **Hide not in use** in the toolbar. To display them again, select :bi-eye: **Show not in use**. The hub remembers your choice.

The badge **not active** marks each reference to something that is not in use. For example, an alias can refer to a model that is switched off. To see the reason, move the mouse over
the badge. In selection lists, the text "(not active)" follows the name. The page of an application uses the same badge for its roots, models and fallbacks.

Changes take effect immediately. A restart is not necessary. Requests that are in progress are completed with the previous settings.

### Gateways

A gateway is a service that hosts models. This topic describes its settings and the available actions.

![The form of a gateway](screenshots/models-gateway.png)

| Setting | Description |
|---|---|
| **Name** | The name of the gateway in the hub. You cannot change it later |
| **Type** | The type of the service: Ollama, OpenRouter or Whisper. A Whisper server converts speech to text |
| **Address** | The address of the service. For Ollama on the same server, enter `http://localhost:11434`. For OpenRouter, enter `https://openrouter.ai/api/v1`. For Whisper, enter the address of its server, for example `http://localhost:8178` |
| **In use** | If this option is off, the hub does not use any model of this gateway |
| **In the cloud** | Select this option if the service runs outside your home network. The hub then treats its models as free or paid models, and never as local models. **This option protects private data. Make sure that it is correct** |
| **Requests at the same time** | The maximum number of parallel requests to all models of this gateway. If other programs also use the server, select a lower value |
| **Requests per minute** | The maximum number of requests per minute. The hub distributes them evenly |
| **Requests per day, in UTC** | The maximum number of requests per day. When it is reached, the models of the gateway are held back until midnight UTC |
| **Seconds to wait for a connection** | If the gateway does not accept the connection within this time, the hub treats it as not reachable |
| **Seconds to hold it back after that** | The time for which the hub does not use a gateway that is not reachable |

For the limits, the value 0 means that there is no limit.

The following actions are available:

- **Test** requests the list of models from the gateway. It does not send a request to a model. Open the list to copy the name of a model. A Whisper server has only one model
  and no list. In this case, the test only checks that the server is ready.
- **Key** stores the access key for the gateway. The hub encrypts the key and does not display it again. To remove the key, save an empty field.
- **Edit** opens the settings.
- **Remove** deletes the gateway. This is possible only if no model uses the gateway.

A successful test does not prove that the key is correct. Some gateways provide their list of models without a key. To check the key, send a request on the page [Try it](#try-it).

### Models

This topic describes the settings of a model. Only the models on this page can be assigned to applications.

![The form of a model](screenshots/models-model.png)

| Setting | Description |
|---|---|
| **Name** | The name of the model in the hub. You cannot change it later |
| **Gateway** | The gateway that hosts the model |
| **Its name at the gateway** | The exact name that the gateway uses, such as `qwen:latest`. Leave this field empty if both names are the same |
| **Short name for these pages** | A shorter name for display on the page Live |
| **In use** | If this option is off, no application can use the model |
| **Runs in the cloud, although its gateway is local** | Select this option if the local server forwards requests for this model to a cloud service. Ollama does this for some models |
| **Can read images** | Select this option if the model supports images. The hub sends requests with images only to these models |
| **Can be held to a JSON schema** | Select this option if the gateway can force the model to follow a schema. Otherwise, the hub only checks the reply afterwards |
| **Context, in tokens** | The maximum amount of text that the model can process in one request. This setting applies only to Ollama. If the field is empty, the setting of the Ollama server applies. **Ollama shortens longer prompts without an error message.** Therefore, enter a sufficiently large value |
| **Price** | The price in dollars for one million tokens, for sent and for received tokens. The price determines the [tier](routing.md#tiers). The hub also uses it to calculate costs that the gateway does not report |
| **Limits** | The same limits as for a gateway, but only for this model. If both have a limit, the lower one applies |

If you may need a model again, switch it off instead of removing it. In both cases, its past jobs remain in the audit.

### Speech models

A speech model converts speech to text. This topic explains how to add one, and how applications use it.

Each model of a gateway with the type **Whisper** is a speech model. It converts speech to text, and cannot do anything else. The column **Can do** shows "Speech" for such a model.

1. Select :bi-plus-circle: next to the heading **Gateways**. Select the type **Whisper** and enter the address of the server.
2. Set **Requests at the same time** to 1. A Whisper server processes one recording at a time.
3. Select :bi-plus-circle: next to the heading **Models**. Select the new gateway and enter a name, for example `whisper-large`.
4. Open the page of the application that needs speech. Add the model to its models.
5. Add a root, for example `dictation`, that starts on this model.

If a local speech model exists, a new application receives the root `dictation` automatically.

You cannot combine speech models and other models in one root. A speech model also cannot be the fallback of another type of model. The hub rejects such a configuration.

### Aliases

An alias is an alternative name for a model. It makes it easier to replace a model.

Example: you create the alias `local-large` for a model, and use the alias in the routing of all applications. Later, you install a better model. You change only the alias, and all applications
use the new model.

An application can use an alias wherever it can use the name of a model. An alias must refer to a model. It cannot refer to another alias.

### Changes that affect applications

If you remove or switch off a model, the routing of an application can become invalid. The hub checks each change before it saves it.

![The question before a change that breaks an application](screenshots/models-breaks.png)

A dialog opens if a root would have no usable model, or would refer to a model that does not exist. It lists the affected applications. You have two options:

- **Cancel** does not save the change. Correct the routing of the applications first, and then repeat the change. We recommend this option.
- **Save all the same** saves the change. Jobs that have no usable model then fail. The affected applications show the message "Its routing has problems".

### Versions, JSON and export

The hub stores each change of the configuration as a new version. The toolbar contains three functions for this purpose. The page of an application has the same functions.

![The versions, each with its author and what was changed](screenshots/models-versions.png)

- :bi-clock-history: **Versions** lists all changes, with the time and the user. Select **Restore** to use an earlier version again. The hub checks the restored version in the same way as any other
  change. It rejects the version if a required item no longer exists.
- :bi-braces: **Edit as JSON** displays the complete configuration as text. This is useful for extensive changes. When you select **Save**, the hub checks the text. If it finds a mistake, it saves
  nothing, and the dialog stays open. For invalid JSON, the message contains the number and the text of the line. For wrong or missing settings, the hub lists all mistakes with their
  position, such as `gateways.studio.enabled`. If a name is misspelt, the hub suggests the correct name.
- :bi-download: **Export** saves the configuration as a file. To import a file, copy its content into **Edit as JSON**.

Versions and exports do not contain keys. For an application, they contain only the roots and the models. They do not contain its permissions and limits.

The message "Somebody has changed this in the meantime" means that another user saved a change after you opened the page. Reload the page, and then repeat your change.

## :bi-key: Applications

On this page, operators define the applications that may use the hub, and configure their routing.

[:bi-key: Open Applications](/applications)

![The list of applications, with their budgets](screenshots/applications.png)

The list shows the permitted tiers, the roots and the costs of each application. The message "Its routing has problems" means that some requests will fail. Open the application to see the details.

To add an application, select :bi-plus-circle: next to the heading **Applications**.

Select the name of an application to open its page. The page contains its permissions and limits, roots, models and keys. It also contains examples for developers. To add a root, a model or a key, select :bi-plus-circle:
next to the heading.

![The page of an application](screenshots/application.png)

**Switch off** blocks an application:

- The hub rejects its new requests immediately, with the status 403.
- The application cannot retrieve the results of earlier jobs.
- Requests that a model is already processing are completed.
- Waiting jobs remain in the queue. They continue when you switch the application on again.
- The keys, the routing, the limits and the history are kept.

You cannot delete or rename an application. This keeps the history in the audit consistent.

### Permissions and limits of an application

An operator defines what an application may use. The routing of the application cannot exceed these permissions.

![The form with the limits of an application](screenshots/application-bounds.png)

| Setting | Description | Initial value |
|---|---|---|
| :tier-local: **Local models** | The application may use local models. Its data remains on your home network | On |
| :tier-free: **Free cloud models** | The application may use free models. Its data is sent to the provider, and the provider may store it | On |
| :tier-paid: **Paid cloud models** | The application may use paid models. This also requires a budget, and a paid model in the routing | Off |
| **Dollars a day**, **Dollars a month** | The [budget](routing.md#budgets) for paid models. Both values must be greater than 0 to use paid models | 0 |
| **Refuse its key on the address without encryption** | The application must use HTTPS. If the key is sent over HTTP, the hub rejects the request and creates an alert. You must then replace the key | Off |
| **It may name a model itself, instead of a root** | The application may use the field `model` to request a specific model. This is useful for programs that compare models | Off |
| **Jobs that may wait at the same time** | The maximum number of waiting jobs. The hub rejects further jobs with the status 429. This protects the hub from a faulty program | 100 |

A new application requires at least one local or free model. To create an application that uses only paid models, first create it with a local model. Then change its models and roots.

### Roots

A root is a named entry point for requests. It determines the models that can receive a request first.

An application sends the name of a root with each request. It does not need to know which models are behind this name. For example, an application can have the roots `explain` and `quiz`. You can change
the model of `quiz` at any time, and you do not need to change the application.

![The form of a root](screenshots/application-root.png)

| Setting | Description |
|---|---|
| **Name** | The name that the application sends in the field `root`. You cannot change it later |
| **Models it starts on** | The models that can receive a new job. If there are several models, the first available model receives the job. The order of the models does not express a preference |
| **Never use a cloud model, not even as a fallback** | Requests to this root are processed only by local models. Use this option for tasks with private data |
| **Hours to answer the same request from the cache** | The time for which a stored answer is used again. The value 0 disables the cache. See [Answers from the cache](routing.md#answers-from-the-cache) |

- **To define a preferred model and an alternative**, select only the preferred model here. Then add the alternative as a [fallback](#fallbacks) of this model.
- **Requests with images** require at least one model in this list that can read images. Otherwise, the hub rejects the request, even if a fallback can read images.
- **Before you remove a root**, make sure that no program uses it. The hub rejects requests to a root that does not exist. Waiting jobs of this root fail.

### Models of an application

This section of the application page lists the models that the application uses, with their settings. You must add a model here before you can use it in a root or as a fallback.

The badge **not active** means that the hub does not use the model at present. Either the model or its gateway is switched off for all applications, or this application has switched off the
model. The hub ignores such a model in roots and fallbacks. When you switch it on again, the hub uses it without further changes.

![The form of a model that an application uses](screenshots/application-model.png)

| Setting | Description |
|---|---|
| **In use** | If this option is off, this application does not use the model. Other applications are not affected |
| **Requests at the same time** | The maximum number of parallel requests from this application to the model |
| **Seconds to wait for a reply** | The time limit for the complete reply. The maximum is 3600 seconds. Long answers and reasoning require more time |
| **Further tries on this model** | The number of additional tries after a failure, before the hub uses a fallback. For example, the value 1 means a maximum of two tries |
| **Tokens of a reply, at most** | The maximum length of a reply. This setting limits the cost. If a reply reaches this length, it is incomplete, and the attempt fails |
| **Let it reason first** | The model analyses the problem before it answers. This can improve the answers to difficult questions. It takes more time, and the provider also charges for the tokens that are used for reasoning |
| **How much** | The amount of reasoning: low, medium or high. This setting applies only to OpenRouter, and only if reasoning is switched on |
| **Hold it to the schema** | The gateway forces the model to follow the schema of the request. The model must support this. If this option is off, the model does not receive the schema. **The prompt must then describe the required format** |
| **Ask the provider to cache the beginning of the prompt** | The provider stores the beginning of the prompt and charges less when it is repeated. This is useful if many requests start with the same long text. It applies only to OpenRouter, and only to models that support it |
| **Sampling** | These settings control how much the answers vary. A low **temperature** produces more predictable answers. A high temperature produces more varied answers. Leave these fields empty unless you have a specific reason |
| **Limits for this application** | The maximum number of requests per minute and per day from this application. They apply in addition to the limits of the model |

### Fallbacks

A fallback is an alternative model. The hub uses it if a model is held back, or if all tries on a model fail. You define the fallbacks at the end of the form of a model.

You can define a separate list of fallbacks for each type of failure. The list **Any failure without its own list** applies to all types that have no list. In many cases, this list is sufficient.

![The lists of fallbacks in the form](screenshots/application-fallbacks.png)

| Type of failure | Description |
|---|---|
| **Rate limit per minute** | The provider rejects requests because there were too many in a short time |
| **Daily limit** | A daily limit of the provider or of the hub has been reached |
| **Not reachable** | The gateway does not respond |
| **Server error** | The gateway reports an internal error |
| **Timeout** | The model did not complete its reply within the time limit |
| **Bad reply** | The reply is empty, is a refusal, or does not follow the schema |
| **Reply cut off** | The reply reached the maximum length. If this list is empty, the list for **Bad reply** applies |
| **Budget spent** | The budget of the application is spent. This applies only to paid models |
| **Passed through by an operator** | An operator selected **Pass through** on the page Live |

- **The order of the models in a list is important.** The second model is used only if the first one is not available. Use the arrow to move a model forward.
- **Place local and free models before paid models.**
- **If a model has no fallback**, a job fails when all tries on this model have failed. If the model is held back, the job waits.

Example: a job starts on a local model.

- For **Bad reply**, select a more capable paid model. Another small model would probably also fail.
- For **Any failure without its own list**, select a free model. In these cases, the local model is only unavailable, and a similar model is sufficient.

### Keys

A key identifies an application to the hub. The application must send it with each request.

![A new key, shown this one time](screenshots/application-key.png)

The hub creates the first key when you add an application. It displays the key at the top of the page of the application.

The hub displays each key only once. It does not store the key itself, and cannot show it again. Therefore, copy a new key immediately. To copy it to the clipboard, select :bi-copy: next to the key. If a key is lost, replace it.

**Hide the key** only removes the key from the page. It does not copy the key.

- **To create a key**, select :bi-plus-circle: next to the heading **Keys**.
- **To replace a key**, select **Replace**. The hub creates a second key. The old key remains valid until you revoke it.
- **To revoke a key**, select **Revoke**. The key becomes invalid immediately. You cannot undo this action.

An application can have two valid keys at the same time. You can therefore replace a key without an interruption:

1. Select **Replace** next to the key, and copy the new key.
2. Enter the new key in the configuration of the program.
3. Check the information "Last used" of the new key, to make sure that the program uses it.
4. Revoke the old key.

If an application already has two valid keys, you must revoke one of them before you can create another one.

Replace a key in the following cases:

- It was sent over a network that is not secure.
- It was stored in a file that other people can read.
- It was published, for example in a public code repository.

A key gives only limited access. It can be used to send requests for its own application, and to read the jobs and the usage of this application.

## :bi-chat-dots: Try it

The page Try it sends a test request. It shows the answer, and how the hub selected the model. It requires the role operator.

[:bi-chat-dots: Open Try it](/try)

1. Select an **application** and a **root**. The hub uses the routing, the permissions and the budget of this application.
2. Optional: select **images**. The formats PNG, JPEG, WebP and GIF are supported.
3. Enter the **prompt**. You can also dictate it. See [Dictating a prompt](#dictating-a-prompt).
4. Optional: enter a **JSON schema**. The reply must then follow this schema.
5. Select **Ask**.

![Try it, with an answer that took three attempts](screenshots/try.png)

The hub recognizes the format of the answer and displays it accordingly. You can select another format above the answer:

- **Markdown** displays headings, lists, tables and code as formatted text. For security, pictures are not loaded, and HTML appears as text.
- **JSON** displays the answer with indentation and colors. This option is available only if the answer is valid JSON.
- **Raw** displays the answer exactly as the model sent it.

Below the answer, the page shows the model, the duration and the cost. It also contains a link to the job in the audit. The table **How it got there** lists each attempt. The topic
[Reasons for a selection](routing.md#reasons-for-a-selection) explains the column **Chosen**.

Note the following:

- **A test is a real request.** It counts towards the limits and the budget of the application. A paid model causes costs.
- The hub records each test with the purpose `try-it`. You can therefore identify tests in the reports.
- A test does not use the [cache](routing.md#answers-from-the-cache).
- You cannot test an application that is switched off.

To test a fallback, perform these steps:

1. On the page Live, select **Pass through** for the first model.
2. Send a test request on this page.
3. On the page Live, select **Use again**.

### Dictating a prompt

You can speak a prompt instead of typing it. The text appears while you are speaking.

The application needs a root that starts on a [speech model](#speech-models). The browser must be connected to Aster over HTTPS.

1. Select :bi-mic: **Dictate the prompt**. The browser asks for permission to use the microphone. Select **Allow**.
2. Speak. The circle around the microphone grows with the volume of your voice.
3. Select **Done**. The hub processes the complete recording once more, and adds the final text to the prompt.
4. Read the text, and correct it if necessary. Then select **Ask**.

![A dictation in progress](screenshots/try-dictation.png)

- **The newest words are grey.** They can still change, because the hub understands a word better when it has heard the following words.
- **The final text can be slightly different** from the text that you saw while speaking.
- **A dictation can take up to 2 minutes.** It then ends automatically.
- **Cancel** discards the dictation. The hub does not store it.
- The hub stores each completed dictation as a job in the audit, with the recording.

## :bi-list-check: Audit

The audit contains all jobs that the hub has received, with all their attempts. It also contains a record of user actions.

[:bi-list-check: Open the audit](/audit)

Use the audit to answer questions such as the following:

- Which requests did an application send yesterday?
- Why did a request fail?
- Which model produced a specific answer?
- Who changed the configuration?

Operators see two buttons at the top of the page. **Jobs** displays the list of jobs. **User actions** displays the record of [user actions](#user-actions).

### Finding a job

The audit lists the most recent jobs first. You can search the whole list, or filter it by column.

![The list of jobs, with sorting and filters in the column headers](screenshots/audit.png)

**To search the list**, enter one or more words in the field **Search all columns**. The hub searches the following columns: Job, Application, Root, Purpose, Reference, Model, Tier and State. It also searches the error messages.
If you enter several words, the list shows only the jobs that contain all of them. For example, `flashcards failed` finds the failed jobs of the application Flashcards. The search does not include prompts and replies.

**To filter by column**, use the controls in the column headers. The topic [Sorting and filtering tables](#sorting-and-filtering-tables) explains them. The following filters are available:

| Column | Filter |
|---|---|
| **Job** | The number of the job |
| **Asked** | The days on which the hub received the job |
| **Application** | One or more applications |
| **Root** | A part of the name of the root |
| **Purpose** | A part of the field `purpose` of the request |
| **Reference** | A part of the field `ref` of the request |
| **Model** | A part of the name of the last model |
| **Tier** | The tier of the last model: local, free or paid |
| **State** | Waiting, running, done, from the cache, failed or cancelled |
| **Attempts** | The number of attempts |
| **Took** | The total duration in seconds |

Searching, sorting and filtering always include all jobs of the audit, not only the jobs on the current page. Select **Show all** to remove the search and all filters.

Each page shows 50 jobs. The number of jobs that were found appears above the list. Use the arrows to go to the next, the previous, the first or the last page.

The column **Attempts** shows 0 if the answer came from the cache. The column **Took** shows the total duration, including the waiting time.

### Reading a job

Select the number of a job to open its page. The page has three sections.

![The page of a job that two attempts on a local model couldn't answer, and a paid one could](screenshots/audit-job.png)

- **Summary.** This section shows the application, the root, the purpose, the times and the result. If the job is a follow-up request, **Follows** contains a link to the earlier job.
- **Attempts.** This table lists each attempt, with its model, the reason for the selection, the outcome, the duration, the tokens and the cost. The word "estimated" means that the
  gateway did not report the cost. The hub then calculates it from the price of the model.
- **Content.** This section is visible only to auditors. It begins with the request of the application and the answer. If the job converted
  speech to text, a player for the recording appears first. Below them are the details of each
  attempt: the data that was sent, the text that the model wrote, and everything that the gateway returned. Select a title to open or close its text. Each text can be displayed as Markdown,
  JSON or raw text, as on the page [Try it](#try-it).

Select **Download all as ZIP** to save the content, the images and the recordings as files.

- The hub records each access to the content, with the name of the user.
- The audit never contains access keys.
- If the content was [pruned](#pruning), the page shows a message instead.

### User actions

The hub records the actions of its users. This list requires the role operator.

![The record of user actions](screenshots/audit-actions.png)

To open the list, select **User actions** at the top of the page Audit. The list includes the following actions:

- Changes to the configuration and to keys
- Pruning of the audit, and the deletion of entries
- Use of the buttons on the page Live
- Access to the content of a job

You can search, sort and filter this list in the same way as the list of jobs. It also has pages of 50 entries.

### Deleting entries of the audit

You can delete jobs and user actions from their lists. This requires the role operator. You cannot undo this action.

![Two selected jobs](screenshots/audit-delete.png)

To delete specific entries, perform these steps:

1. Select the check box of each entry. To select all entries on the current page, select the check box in the header of the table.
2. Select **Delete selected**, and confirm the action.

To delete many entries, perform these steps:

1. Search or filter the list until it shows only the entries that you want to delete.
2. Select **Delete all found**, and confirm the action. This deletes the entries on all pages. If there is no search and no filter, the button is named **Delete all**, and it deletes the whole list.

Note the following:

- **Deleting a job also deletes its prompts, replies and attempts.** An image is deleted when no remaining job uses it.
- Requests, tokens and costs remain in [Usage and cost](#usage-and-cost) as daily totals. The table "Why did we pay?" no longer includes the deleted jobs.
- The hub does not delete jobs that are waiting or running.
- Entries that arrive after the list was loaded are not deleted.
- The selection applies only to the current page. It is removed when you go to another page.
- If there are many jobs, the hub continues in the background. The page [Storage](#storage) shows the progress.
- The hub records each deletion as a new user action.

To delete only the prompts and replies, and to keep the jobs in the list, use [Pruning](#pruning).

## :bi-bar-chart: Usage and cost

This page shows how much the hub was used, the cost, and the reasons for the cost.

[:bi-bar-chart: Open Usage and cost](/usage)

Select a period. You can also select one application. The page initially shows all applications for the last 30 days.

![Usage and cost for 30 days](screenshots/usage.png)

| Key figure | Meaning |
|---|---|
| **Paid** | The total cost of paid models |
| **Requests to models** | The number of attempts. If a job required two attempts, both are counted |
| **Tokens** | The total number of tokens that were sent and received |
| **Speech written down** | The total duration of the speech that was converted to text. Speech models do not use tokens. This figure is displayed only if there was speech in the period |
| **Answers from the cache** | The number of jobs that were answered from the cache, without a model |
| **Saved** | An estimate of the amount that you saved. It is the cost of all local, free and cached answers, calculated with the price of one paid model. You select this model on the page [Settings](#settings) |

The last two key figures are displayed only if all applications are selected.

The tables below the chart show the totals for each application, purpose and model. The column **Failed** shows the number of failed attempts. It also includes failed attempts of jobs that were
successful in the end.

A day on this page begins at midnight in the time zone of the server.

### Why did we pay

This table lists each use of paid models with its reason. Use it to find ways to reduce costs.

![Two reasons for paying: bad replies, and a daily limit](screenshots/usage-why.png)

| Reason | Possible action |
|---|---|
| in its root | The root starts on a paid model. Select a local or free model for the root, and use the paid model as a fallback |
| after … failed: bad reply | The less expensive model did not return a valid reply. Improve the prompt or simplify the schema. If this does not help, the task may require the paid model |
| after … failed: timeout | The less expensive model needed too much time. Increase its time limit, or divide the task into smaller requests |
| after … failed: reply cut off | The reply was longer than permitted. Increase the value **Tokens of a reply, at most** |
| instead of …, held back: not reachable | The local server was not available. Check the server |
| instead of …, held back: daily limit | The free model reached its daily limit. Send less urgent requests with a lower [urgency](routing.md#urgency-of-a-request) |
| asked for by the caller | The application requested the paid model by name |

## :bi-hdd: Storage

This page shows the disk space that the audit uses, and how long the available space will last. Operators can also delete old data here.

[:bi-hdd: Open Storage](/storage)

![The page Storage](screenshots/storage.png)

| Key figure | Meaning |
|---|---|
| **Used by the audit** | The size of all stored requests, replies and images |
| **Free on the disk** | The available space on the disk. Other programs use the same disk |
| **Growth per day** | The average daily growth during the last 30 days. It is available after 3 days |
| **Until sending stops** | The estimated number of days until the hub must stop. The estimate assumes that disk usage continues to grow at the same rate. It includes the growth of other programs |

The tables show the size by type of data, application and month. The hub stores an image only once, even if it is sent several times. Therefore, images are included only in the first table.

**The hub does not delete data automatically.** If the free space falls below the limit on the page [Settings](#settings), the hub stops sending requests. Jobs then
wait. The hub sends alerts well before this happens.

### Pruning

Pruning deletes old data from the audit. It requires the role operator. You cannot undo this action.

1. Select the **period** and the **application**. Both days are included.
2. Decide whether to select the option **Also what reports need**. The table below explains its effect.
3. Select **Show what it frees**. The hub displays the number of jobs and the disk space. It does not delete anything in this step.
4. Select **Prune…**, and confirm the action.

![What pruning a month would free](screenshots/storage-prune.png)

Pruning runs in the background. You can leave the page. Select **Stop** to end it early. Data that has already been deleted cannot be restored.

| Data | Option not selected | Option selected |
|---|---|---|
| Prompts, replies and images | Deleted | Deleted |
| The job and its attempts in the audit | Kept | Deleted |
| Requests, tokens and costs on the page Usage and cost | Kept | Kept, as daily totals |
| The table "Why did we pay?", and the number of answers from the cache | Kept | Deleted for this period |

- **In most cases, do not select the option.** The prompts, replies and images use most of the space.
- The hub does not delete jobs that have not ended.
- The hub deletes an image only when no remaining job uses it.
- There is no backup of the prompts, replies and images. Download the content that you want to keep before you prune it.

## :bi-clock-history: Jobs

This page shows the scheduled tasks of the hub. These tasks are different from the jobs of applications. The page requires the role operator.

[:bi-clock-history: Open Jobs](/jobs)

![The page Jobs, with its one task and its last runs](screenshots/jobs.png)

The hub has one scheduled task, with the name `storage`. It runs every night and performs two functions:

- It records the disk space that the audit uses. The hub needs this information to estimate how long the space will last.
- It compares the stored files with the database. The column **Remarks** shows whether they agree.

The following actions are available:

- **Run now** starts the task immediately.
- **Delete selected** deletes the selected entries from the list of past runs.
- **Delete all found** deletes all entries that match the filters of this list, including entries on other pages. If no filter is active, it deletes the whole list.
- **Show all** removes all filters of this list. The button appears only if a filter is active.

Deleting entries does not delete any other data.

Select a remark in the list to see its details.

## :bi-sliders: Settings

This page contains the settings that apply to the whole hub. It requires the role operator.

[:bi-sliders: Open Settings](/settings)

![The settings of the hub](screenshots/settings.png)

The hub saves a setting when you leave the field. The change takes effect immediately.

| Setting | Initial value | Description |
|---|---|---|
| **Sending stops when less than this is free** | 10 GB | If less space is available, the hub stops sending requests. Jobs wait until space is available again |
| **Warn when less than this is free** | 50 GB | The hub creates a warning if less space is available |
| **Warn when space lasts for fewer days than this** | 30 | The hub creates a warning if the available space will last for fewer days |
| **Report an error when space lasts for fewer days than this** | 7 | The severity of this alert changes to error. Aster then sends a mail immediately |
| **Hours before midnight UTC from which a job for 'today' may use paid models** | 2 | See [Urgency of a request](routing.md#urgency-of-a-request) |
| **Warn when a job for 'now' has waited for this many minutes** | 10 | The hub creates a warning if an urgent job waits longer |
| **Paid model whose price is used to estimate what was saved** | None | The hub uses this price to calculate the key figure **Saved** on the page [Usage and cost](#usage-and-cost) |
