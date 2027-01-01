# How a model is chosen

This part explains the rules that the hub uses to select a model for a request.

## How a job is processed

This topic describes the steps from the receipt of a request to its result.

1. **Validation.** The hub checks the request and stores it in the audit.
2. **Cache.** If the cache is enabled for the root, the hub searches for a stored answer to the same request. If it finds one, it returns this answer. The job is then
   complete.
3. **Waiting.** The job waits until a permitted model is available. If a model is available immediately, the job does not wait.
4. **Attempt.** The hub sends the request to the model.
5. **Check of the reply.** The hub checks that the reply is complete. If the request contains a schema, the hub also checks that the reply follows the schema.
6. **Retry.** If the attempt fails, the hub sends the request to the same model again. The setting **Further tries on this model** determines how often.
7. **Fallback.** If all tries fail, the hub sends the job to the [fallbacks](pages.md#fallbacks) of the model. Each fallback has its own number of tries, and can have
   fallbacks of its own.
8. **Result.** The job ends when a model returns a valid reply. If no model is left, the job fails.

The hub does not return to a model whose tries are used up. Therefore, two models can name each other as fallbacks. This does not cause an endless loop.

## Order of waiting jobs

Several jobs can wait for the same model. The hub then applies the following rules, in this order.

1. **Urgency.** Jobs with the urgency `now` are processed first. Jobs with the urgency `today` follow, and then jobs with the urgency `whenever`.
2. **Equal treatment of applications.** If jobs have the same urgency, the applications take turns. An application that submits a thousand jobs does not block the other
   applications.
3. **Age.** Within one application, the oldest job is processed first.

The hub assigns a job to a model only when the model is available. If a root starts on two models, the first available model receives the next job. As a result, the faster
model processes more jobs.

## Tiers

The tier is the cost category of a model. The hub determines it from the settings of the model and its gateway.

| Tier | Condition | Data is sent to the cloud | Costs money |
|---|---|---|---|
| :tier-local: **Local** | Neither the model nor its gateway is marked as a cloud service | No | No |
| :tier-free: **Free** | The model runs in the cloud, and both of its prices are 0 | Yes | No |
| :tier-paid: **Paid** | The model runs in the cloud, and has a price above 0 or no price | Yes | Yes |

A cloud model without a price is treated as a paid model. This prevents unexpected costs.

Three settings determine which tiers a job can use. All three must permit the tier:

1. The [permissions of the application](pages.md#permissions-and-limits-of-an-application).
2. The models that are assigned to the application.
3. The option **Never use a cloud model, not even as a fallback** of the root.

## Busy and held-back models

A model can be unavailable for two different reasons. The hub treats them differently, and this difference has a direct effect on your costs.

**Busy** means that the model is working, but cannot accept another request at this moment. It has reached its maximum number of parallel requests, or its limit of requests per
minute. This state normally lasts only a short time. The job **waits** for the model. The hub does not use a fallback.

**Held back** means that the model cannot be used for a longer time. For example, its server is switched off. The job does not wait for this model. The hub sends it to a
**fallback** immediately.

Example: a root starts on a local model, and the fallback is a paid model. Ten requests arrive at the same time.

- If the local model is busy, the requests wait and are processed one after another. They cost nothing.
- If the local server is switched off, the model is held back. The requests go to the paid model.

The following table lists the reasons for holding a model back.

| Reason | Duration |
|---|---|
| The provider rejects requests because of a rate limit | The time that the provider specifies. If it specifies none, one minute |
| A daily limit has been reached | Until midnight UTC |
| The gateway is not reachable | Until the gateway responds again. The hub checks it every minute. It then sends one request at a time until a request succeeds |
| The key is rejected, the credit is used up, or the model is not installed | 10 minutes. The hub then tries the model again. You can end this state earlier with **Release** |
| The budget of the application is spent | Until the next day or the next month. This applies only to the paid models of this application |
| An operator selected **Pass through** | Until an operator selects **Use again** |

If a model is held back and has no available fallback, the job waits. It does not fail.

## Failed attempts

An attempt can fail for several reasons. This topic explains which failures count as a try, and what the hub does next.

| Failure | Counts as a try | Next step |
|---|---|---|
| Rate limit, daily limit, or gateway not reachable | No | The model is held back |
| Server error | Yes | The hub waits before the next try. The first pause is 1 second. Each further pause is twice as long, up to 30 seconds |
| Timeout | Yes | The hub starts the next try |
| Bad reply, or reply cut off | Yes | The hub starts the next try |
| The gateway rejected the request as invalid | Uses all remaining tries | The hub uses the fallbacks. The same model would reject the request again |
| The hub was restarted during the attempt | No | The hub repeats the attempt. If the model is a paid model, the provider may charge for both attempts |

The hub checks the form of a reply, not its content. If an application is not satisfied with the content of an answer, it can send a
[follow-up request](calling.md#follow-up-requests).

## Reasons for a selection

The column **Chosen** shows why the hub selected a model. It appears on the page of a job in the audit, and on the page Try it.

| Reason | Meaning |
|---|---|
| in its root | The root names this model. This is the normal reason for the first attempt |
| retry after … | The previous attempt on the same model failed |
| again after … | The same model is used again after it was held back |
| instead of …, held back: … | The preferred model was held back. This model is its fallback |
| after … failed: … | All tries on the previous model failed. This model is its fallback |
| instead of …, which the caller didn't want | The application excluded the previous model with the field `notModel` |
| asked for by the caller | The application requested this model by name |

## Urgency of a request

An application can state how urgently it needs an answer. It uses the field `when` for this purpose. Less urgent requests can avoid the cost of paid models.

| Value | Use of paid models | Typical use |
|---|---|---|
| `now` | Permitted at any time | A user is waiting for the answer |
| `today` | Permitted only in the last hours before midnight UTC. The initial setting is 2 hours | Nightly processing, imports |
| `whenever` | Never | Work that can take several days |

Example: the free models have reached their daily limit. A job with the value `now` goes to a paid fallback. A job with the value `whenever` waits until the free models are
available again on the next day.

A job with the value `today` or `whenever` must be submitted as a [background job](calling.md#background-jobs).

UTC is the international standard time. The hub uses it for daily limits because the providers use it.

## Budgets

A budget limits the amount that an application can spend on paid models. Each application has a daily budget and a monthly budget.

- **Both budgets must have money available.** If one of them is 0, the application cannot use paid models.
- **When a budget is spent**, the paid models are held back for this application. Its jobs go to the fallbacks for **Budget spent**. If no such fallback is available, the
  jobs wait.
- **Local and free models** remain available.
- A day and a month begin at midnight in the time zone of the server.
- The actual cost can be slightly higher than the budget. The cost of a request is known only after it is complete. Requests that are already in progress are not stopped.
- The hub sends an alert when 80% of a budget is spent, and another one when it is fully spent.

To make paid models available again immediately, increase the budget. See [Permissions and limits of an application](pages.md#permissions-and-limits-of-an-application). Waiting jobs then
continue automatically.

## Answers from the cache

The cache stores answers. If an application sends the same request again, the hub returns the stored answer. This is immediate and costs nothing.

You enable the cache for each [root](pages.md#roots). Enter the number of hours for which an answer remains valid.

Two requests are the same only if all of the following are identical: the application, the root, the messages, the images and the schema. A difference of one character is
sufficient to make them different.

- **Suitable requests** have one correct answer. Examples are the explanation of a term, and the classification of an image.
- **Unsuitable requests** need a different answer each time. An example is the creation of a new quiz.
- **Changes to a model or its options** do not remove stored answers. They remain valid until their time expires. To prevent this, set the number of hours to 0 temporarily.
- An application can bypass the cache for a single request with the field `fresh`.
- The cache cannot use answers that have been pruned from the audit.
