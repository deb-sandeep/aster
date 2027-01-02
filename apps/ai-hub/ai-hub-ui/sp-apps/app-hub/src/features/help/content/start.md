# Getting started

This part explains the purpose of the AI hub, the terms that it uses, and how to set it up.

## What the hub does

The AI hub routes requests from your applications to AI models. It selects the model according to the routing that is configured for the calling application.

This is the most important function of the hub. An application does not contact an AI model directly, and it does not need to know which model answers. It sends its request to the hub,
together with an access key. The key identifies the application. The hub then applies the routing of this application.

Each application has its own routing. An operator configures it on the page [:bi-key: Applications](/applications). The routing answers three questions:

| Question | Configured with |
|---|---|
| Which models can receive a request first? | [Roots](pages.md#roots). A root is a named entry point, such as "classify". The application sends the name of a root with each request |
| How does the application use each model? | [Models of an application](pages.md#models-of-an-application). Examples are the time limit and the number of tries |
| Which model is used if a model fails or is unavailable? | [Fallbacks](pages.md#fallbacks). You can define different fallbacks for different types of failure |

Example: two applications send a request at the same time.

- The application "Finance" processes private data. Its routing contains only a local model. If this model is unavailable, the request waits.
- The application "Flashcards" has a local model as its first choice. Its fallback is a free cloud model. If the local model is unavailable, the free model answers.

You can change the routing at any time. You do not need to change the application.

The part [How a model is chosen](routing.md#how-a-model-is-chosen) explains the routing rules in detail.

In addition to routing, the hub provides the following functions:

| Function | Description |
|---|---|
| **Cost control** | You can configure local and free models as the first choice. Paid models are used only if you permit them. Their use is limited by a [budget](routing.md#budgets) |
| **Limits** | The hub limits the number of parallel requests, requests per minute and requests per day. You can set limits for each gateway, model and application |
| **Audit** | The hub stores every request and every reply in the [audit](pages.md#audit). If the hub cannot store a request, it does not send it |
| **Speech to text** | The hub converts speech to text, from a recording or while a person is speaking. See [Speech](calling.md#speech) |
| **Monitoring** | The page [Live](pages.md#live) shows current activity. The page [Usage and cost](pages.md#usage-and-cost) shows past activity |

The hub has two limitations:

- It does not run agents or tools.
- It does not remember conversations. To continue a conversation, the application must send the earlier messages again.

## Terminology

This topic defines the terms that are used in the hub and in this manual.

| Term | Definition |
|---|---|
| **Gateway** | A service that hosts AI models. Examples are an Ollama server on your network, OpenRouter, and a Whisper server for speech. This term does not refer to the gateway of Aster |
| **Model** | An AI model that is available through a gateway |
| **Alias** | An alternative name for a model. You can assign the alias to a different model later. Applications that use the alias then use the new model |
| **Tier** | The cost category of a model: local, free or paid. See [Tiers](routing.md#tiers) |
| **Application** | A program that uses the hub. Each application has its own keys, permissions and routing |
| **Routing** | The configuration that determines which models serve an application. It consists of roots, models and fallbacks |
| **Root** | A named entry point in the routing of an application. The application sends the name of a root with each request. The root determines which models can receive the request first |
| **Job** | One request from an application. A job exists from the time the hub receives the request until it has a final result |
| **Attempt** | One transmission of a job to one model. A job can require several attempts |
| **Fallback** | An alternative model. The hub uses it if the previous model fails or is unavailable |
| **Held back** | The state of a model that the hub temporarily does not use. For example, a model is held back when it has reached its daily limit |
| **Token** | The unit in which AI models measure text. A token is a short piece of text, often part of a word. Providers charge by the number of tokens |
| **Dictation** | Speech that the hub converts to text while the person is speaking |
| **Schema** | A formal description of the structure of a JSON reply. An application can require that a reply follows a schema |

## Roles and permissions

The hub has three roles. An administrator of Aster assigns them on the page Admin > Users.

| Role | Permissions |
|---|---|
| `viewer` | Open the hub. View Live, the list of jobs, Usage and cost, Storage, and this manual |
| `auditor` | Read the prompts, replies and images in the audit, and listen to the recordings. The hub records each access |
| `operator` | Change gateways, models, applications, keys and settings. Delete audit data. Use Try it, and the buttons on Live |

- **Every user needs the role `viewer`.** A user without this role cannot open the hub, even if the user has another role.
- The role `operator` does not permit a user to read prompts and replies. This requires the role `auditor`.
- Administrators of Aster have all three roles.
- The menu shows only the pages that the user is permitted to open.

Applications do not have roles. An application identifies itself with a [key](pages.md#keys). A key does not give access to the pages of the hub.

## Setting up the hub

This procedure describes how to configure a new hub. You need the role `operator`.

Perform the steps in the order shown. A new application receives its initial routing from the models that exist at that time. Therefore, add the models before you add an application.

1. **Add a gateway.** Open [:bi-cpu: Gateways and models](/models) and select :bi-plus-circle: next to the heading **Gateways**. For an Ollama server on the same computer, enter the address
   `http://localhost:11434`.
2. **Store the key of the gateway.** This step is necessary only for a cloud gateway. Select **Key** and enter the key that the provider gave you.
3. **Test the gateway.** Select **Test**. The hub displays the models that the gateway offers.
4. **Add the models.** Select :bi-plus-circle: next to the heading **Models** for each model that you want to use. Copy the exact name from the test result into the field **Its name at the gateway**. For a
   cloud model, also enter its price. The hub treats a cloud model without a price as a paid model.
5. **Add an application.** Follow the procedure in [Connecting an application](#connecting-an-application).
6. Optional: **add a model for speech.** Follow the procedure in [Speech models](pages.md#speech-models).
7. **Send a test request.** Open [:bi-chat-dots: Try it](/try) and send a request.

## Connecting an application

This procedure describes how to give an application access to the hub.

1. Open [:bi-key: Applications](/applications) and select :bi-plus-circle: next to the heading **Applications**.
2. Enter a name, and select the types of models that the application may use. For private data, such as financial or medical data, select only local models. Free models
   run in the cloud, and their providers may store the data that they receive.
3. Select **Add**. The hub creates the application and opens its page. The application has one root with the name `default`. This root starts on the first local model. The
   other permitted local and free models are its fallbacks. The hub does not add paid models automatically. You must add them yourself.
4. Select :bi-copy: to copy the key that appears at the top of the page. The hub creates the first key together with the application, and displays it only once.
5. Store the key in the configuration of your program. The section **How to call it** contains examples for `curl`, PHP and Java.
6. Test the routing on the page [:bi-chat-dots: Try it](/try).
7. Start your program. Observe its first requests on the page [:bi-activity: Live](/live).

Recommendations:

- **Create a separate application for each program.** Each program then has its own costs, limits and keys.
- **Create a separate root for each type of task.** You can then assign a different model to one task. This does not require a change to the program.
- **Send a `purpose` with each request.** An example is "explain-term". The reports group the requests by purpose.
