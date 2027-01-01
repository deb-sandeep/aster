# Getting started

What the AI hub is for, the words on its pages, and the first steps.

## What the hub does

Every program at home that needs an AI model asks the hub, and the hub decides which model answers.

A program sends a question with its key. The hub picks a model, waits if none is free, tries another one if the first fails, and returns the answer.
That gives one place for five things:

| Task | How the hub does it |
|---|---|
| **Choosing a model** | Programs name a [root](pages.md#roots), such as "classify", not a model. You decide behind it which models answer |
| **Saving money** | Local and free models come first. Paid ones answer only if you allow it, and within a [budget](routing.md#budgets) |
| **Keeping to limits** | Parallel requests, requests per minute and per day, for each gateway, model and application |
| **Recording everything** | Every request and every reply is stored in the [audit](pages.md#audit). If it can't be stored, nothing is sent |
| **Showing what happens** | [Live](pages.md#live), and afterwards in [Usage and cost](pages.md#usage-and-cost) |

The hub doesn't run agents or tools, and keeps no conversations. A program that wants to continue one sends the earlier messages again.

## Words used here

The words that appear on all pages, and what they mean.

| Word | Meaning |
|---|---|
| **Gateway** | Where models are hosted: an Ollama server at home, or OpenRouter. Not Aster's own gateway |
| **Model** | One model on one gateway, under a name that you choose |
| **Alias** | A second name for a model, which stays when you replace the model behind it |
| **Tier** | Local, free or paid. See [Tiers](routing.md#tiers) |
| **Application** | A program that uses the hub, with its own key, permissions and routing |
| **Root** | A name that an application asks for. It says on which models a request starts |
| **Job** | One request of an application, from the question until it has a result |
| **Attempt** | One try of a job on one model. A job can need several |
| **Fallback** | The models that a job goes to when a model fails or can't be used |
| **Held back** | A model that can't be used for a while, such as after reaching its daily limit |

## Who may do what

Three roles, which an admin of Aster grants under Admin > Users. Admins have all of them.

| Role | Allows |
|---|---|
| `viewer` | Opening the hub: Live, the list of jobs, Usage and cost, the sizes in Storage, and this help |
| `auditor` | Also reading prompts, replies and images in the audit. Each time is recorded |
| `operator` | Also every change: gateways, models, applications, keys, settings, pruning, Try it, and the buttons on Live |

- **Give `viewer` with the others.** Without it, the hub's pages don't open.
- `operator` doesn't include reading content. That needs `auditor`.
- Pages that somebody may not use aren't in their menu.

Programs don't have roles. They use a [key](pages.md#keys), which works only for asking, and never for these pages.

## Setting up the hub

From an empty hub to the first answer, in five steps. It needs the role `operator`.

1. **Add a gateway** on [:bi-cpu: Gateways and models](/models). For Ollama on the same server, the address is `http://localhost:11434`. Press **Test**: it lists the
   models that the gateway offers.
2. **Store the key** of a cloud gateway, with the button **Key**.
3. **Add the models** you want to use. Copy each name exactly from the list of the test into "Its name at the gateway". Fill in
   the price of cloud models: without one, a model counts as paid.
4. **Add an application**, as described in [Connecting an application](#connecting-an-application).
5. **Ask something** on [:bi-chat-dots: Try it](/try).

The order matters: a new application gets its first routing from the models that exist at that moment.

## Connecting an application

How a program gets access, and what to decide for it.

1. Open [:bi-key: Applications](/applications) and press **Add application**.
2. **Choose what it may use.** Free models are in the cloud, and their providers may keep what they are sent. For private data, such as finances
   or health, allow only local models.
3. Press **Add**. The application opens, with a root called `default` that starts on the first local model and goes on to the others.
4. Under **Keys**, press **Make a key**, and copy it at once. It is shown only this time.
5. Put the key into the program's own configuration. Under **How to call it** are examples for `curl`, PHP and Java, with the address of this server.
6. Try the routing on [:bi-chat-dots: Try it](/try), then watch the program's first real requests on [:bi-activity: Live](/live).

Good habits:

- **One application for each program**, so that each has its own costs, limits and key.
- **One root for each kind of task**, so that you can later move one task to a better or cheaper model without touching the program.
- **Let the program send a `purpose`**, such as "explain-term". Reports are grouped by it.
