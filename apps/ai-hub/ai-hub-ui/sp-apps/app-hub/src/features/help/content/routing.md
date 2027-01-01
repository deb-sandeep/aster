# How a model is chosen

The rules behind every request. They explain why a job waits, moves on, or costs money.

## The way of a job

From the question to the answer, step by step.

1. **The request is checked**, and stored in the audit.
2. **The cache** is asked, if the root has one.
3. **The job waits** until a model that it may use is free. Often that takes no time at all.
4. **A model answers.** The hub checks that the reply is complete and, if there is a schema, that it follows it.
5. **If that fails**, the same model tries again, as often as its "further tries" allow.
6. **After that**, the job goes to the model's [fallbacks](pages.md#fallbacks) for that kind of failure. They have tries and fallbacks of their own.
7. **The job ends** with an answer, or as failed when no model is left.

Each model gets a job only until its tries are used up, so lists that lead in a circle do no harm.

## Who comes first

The order in which waiting jobs are taken.

1. Jobs for `now`, then those for `today`, then those for `whenever`.
2. Among equals, applications take turns. A thousand jobs of one don't hold up a single one of another.
3. Within an application, the oldest first.

The model is chosen as late as possible. If a root starts on two models, the faster one simply takes more of the work.

## Tiers

Every model is local, free or paid. The hub works that out from its settings.

| Tier | Which models | Leaves the house | Costs money |
|---|---|---|---|
| :tier-local: **Local** | Neither the model nor its gateway is marked as cloud | No | No |
| :tier-free: **Free** | In the cloud, with both prices 0 | Yes | No |
| :tier-paid: **Paid** | In the cloud, with a price or without any | Yes | Yes |

A cloud model without a price counts as paid, to be on the safe side.

What a job may use is limited three times: by what the [application may do](pages.md#what-an-application-may-do), by its models, and by the root's
"Never use a cloud model".

## Busy or held back

The most important difference for understanding the hub: a job waits for a busy model, and avoids one that is held back.

**Busy** means that the model has enough to do right now. The job waits, also if a paid fallback is free. Otherwise every rush would cost money. Keeping to a number of requests
per minute is the same.

**Held back** means that the model can't be used for a while. The job goes to the fallbacks at once.

| A model is held back | Until |
|---|---|
| Its provider asks to wait | The time it says, or else a minute |
| A daily limit is reached | Midnight UTC |
| Its gateway isn't reachable | It answers again. The hub checks every minute, and sends one request at a time until one is answered |
| Its key is refused, its credit is used up, or it isn't installed | 10 minutes, then it is tried again. Or until you press **Release** |
| The application's budget is spent | The next day or month. Only for this application |
| An operator passes it through | The operator ends it |

If a model is held back and no fallback is left, the job waits. It doesn't fail.

## When an attempt fails

What counts as a failure, and whether it uses up a try.

| Failure | Uses a try | What follows |
|---|---|---|
| Rate limit, daily limit, not reachable | No | The model is held back |
| Server error | Yes | A pause before the next try: 1 second, then 2, then 4, up to 30 |
| Timeout | Yes | The next try |
| Bad reply, reply cut off | Yes | The next try |
| The gateway refused the request | All of them | The fallbacks, since it would be refused again |
| The hub was restarted | No | The job is tried again. A paid request can then cost twice |

**An application that doesn't like an answer** sends a new job that [follows](calling.md#asking-again) the first.

## Reasons for a choice

What the column Chosen in the audit and on Try it means.

| Reason | Meaning |
|---|---|
| in its root | The normal case: the first attempt, on a model of the root |
| retry after … | The same model again, after a failure |
| again after … | The same model, after it was held back |
| instead of …, held back: … | The better model couldn't be used |
| after … failed: … | The earlier model had used up its tries |
| instead of …, which the caller didn't want | The program asked for another model with `notModel` |
| asked for by the caller | The program named the model |

## Now, today or whenever

A program can say how soon it needs an answer. Patience saves money.

| `when` | Paid models | For |
|---|---|---|
| `now` | At once, if the routing leads there | Somebody is waiting |
| `today` | Only in the last hours before midnight UTC, 2 at first | Nightly lists, imports |
| `whenever` | Never | Work that can take days |

A job for `today` or `whenever` must be sent as a [background job](calling.md#background-jobs). When the free models are used up, it waits for the next day instead of paying.

## Budgets

How much an application may spend on paid models, each day and each month.

- **Both must have something left.** A budget of 0 means no paid models at all.
- **When one is spent**, paid models are held back for this application. Its jobs go to the fallbacks for **Budget spent**. If there are none, they wait.
- **Local and free models go on** as before.
- Days and months are those of the server's time zone.
- A budget can be passed by a little, by requests in flight when it runs out. Their cost is known only afterwards.
- An alert comes at 80% and when it is spent.

To help an application at once, raise its budget under [What an application may do](pages.md#what-an-application-may-do). Waiting jobs go on by themselves.

## Answers from the cache

The same question again can get the stored answer, free and at once.

Set the hours for a [root](pages.md#roots). "The same" means the same application, root, messages, images and schema, to the letter.

- **Good for** questions with one right answer, such as explaining a term or classifying an image.
- **Bad for** anything that should differ each time, such as a new quiz.
- **After you change a model or its options**, old answers stay valid until their hours are over. Set the hours to 0 for a while if that matters.
- A program can avoid the cache for one request with `fresh`.
- Answers that were pruned can't be used.
