# Troubleshooting

This part explains the alerts of the hub, and how to solve common problems.

## Alerts of the hub

The hub reports problems to Aster. This topic lists the alerts and the recommended actions.

Aster displays the alerts under the bell symbol :bi-bell:. It sends errors by mail immediately, and warnings in a daily summary.

| Alert | Severity | Action |
|---|---|---|
| The AI hub sends nothing, because its audit can't be stored | Critical | Make space available on the disk, or [prune](pages.md#pruning) the audit. The hub then continues automatically |
| … can't be used | Error | Read the reason in the alert. For a gateway, check that the server is running, that the key is correct, and that credit is available. For a model, check that it is installed. Then select **Release** on the page [:bi-activity: Live](/live) |
| The AI budget of … is spent | Error | Increase the budget, or wait for the next day or month |
| The AI key of … was sent over HTTP | Error | Correct the address in the program. Then replace the [key](pages.md#keys), because it was sent without encryption |
| Space for the audit of the AI hub runs out | Warning. Error in the last days | [Prune](pages.md#pruning) old data |
| The AI budget of … is nearly spent | Warning | 80% of the budget is spent. Check the table ["Why did we pay?"](pages.md#why-did-we-pay) |
| Most requests to … fail | Warning | At least half of the requests in the last hour failed. The hub reports this only if there were 10 requests or more. Open a failed job in the [:bi-list-check: audit](/audit) |
| Jobs for 'now' have been waiting for more than 10 minutes | Warning | See [Jobs do not start](#jobs-do-not-start) |
| The daily limit of … is reached | Information | Normally no action is necessary. The limit is reset at midnight UTC |

Most alerts end automatically when the problem is solved. The alert about a key that was sent over HTTP is an exception. You must close it yourself.

## Jobs do not start

Jobs can remain in the list **Waiting** for a long time. This topic explains the possible causes.

Open the page [:bi-activity: Live](/live). The list shows the model that each job is waiting for, and the reason.

| Reason shown | Cause | Solution |
|---|---|---|
| No reason, only the model | The model is busy | Wait until the model is available. If the server has sufficient capacity, increase the number of parallel requests |
| budget spent | Only a paid model is available, and the budget is spent | Increase the budget. Alternatively, add a local or free model as the fallback for **Budget spent** |
| daily limit | The model has reached its daily limit | Add a fallback, or wait until midnight UTC |
| not reachable | The gateway does not respond | Start the server of the gateway. The hub detects it within one minute |
| passed through | An operator selected **Pass through**, and the model has no fallback | Select **Use again** |
| needed today, needed whenever | The urgency of the job does not permit paid models at this time | No action is necessary |

Also check the following:

- **Is there a red message at the top of Live?** The hub cannot store audit data. It does not send any requests until the problem is solved.
- **Is the application switched on?** Jobs of an application that is switched off are not processed.

## A job has failed

The audit shows why a job has failed. This topic lists the most common reasons and their solutions.

Open the job in the [:bi-list-check: audit](/audit). Read the column **Outcome** for each attempt, starting with the first.

| Outcome | Solution |
|---|---|
| No complete reply in … seconds | Increase the time limit of the model. Alternatively, switch off reasoning, or divide the task into smaller requests |
| The reply was cut off at the limit for its length | Increase the value **Tokens of a reply, at most** |
| The reply doesn't follow the schema, or isn't JSON | Switch on **Hold it to the schema**, or simplify the schema. Alternatively, select a more capable model as the fallback for **Bad reply** |
| The model isn't installed on the server | Correct the field **Its name at the gateway**, or install the model |
| OpenRouter refused the key | Store the correct key for the gateway |
| The credit at OpenRouter is used up | Add credit to your OpenRouter account. Then select **Release** on the page Live |
| No model is left that may answer it | The routing was changed while the job was waiting. Correct the routing, and send the request again |

To prevent a job from failing because of a single model, add [fallbacks](pages.md#fallbacks) to the model.

## A program cannot connect

Perform the following checks in the order shown.

1. **Check the connection to the server.** Open `http://<server>/ai/v1/Usage` in a browser on the same computer. If the message "Send a key…" appears, the hub is reachable.
2. **Status 401:** the key is incorrect or revoked. Check that the key was copied completely, without additional spaces or line breaks.
3. **Status 403:** read the message. The application is switched off, or it must use HTTPS.
4. **Status 404 for a root:** the application does not have a root with this name. The name is case-sensitive.
5. **Certificate error:** the program uses HTTPS, but does not trust the certificate authority of Aster. Add the certificate to the list of trusted authorities. Java has its own list. If the
   data is not sensitive, you can use the HTTP address instead.
6. **Status 429 after several incorrect keys:** wait one minute, and then try again with the correct key.

If the problem continues, compare the request with the example on the page of the [:bi-key: application](/applications).

## Answers are slow

First determine whether the time is spent on waiting or on processing. The solution depends on the result.

Open the page [:bi-activity: Live](/live), and check whether the job is in the list **Waiting** or **In flight**.

If the jobs spend most of the time **waiting**, the model receives too many requests:

- Add a second model to the root.
- Send less urgent requests with the urgency `today` or `whenever`.

If the jobs spend most of the time **in flight**, the model needs a long time for each answer:

- Switch off reasoning for the model.
- Limit the length of replies.
- Send smaller images.
- Use a smaller model.

Two further causes apply to Ollama:

- The first answer after a pause takes longer, because Ollama must first load the model into memory.
- Several models on the same server compete for memory. The use of fewer models can be faster.

## Costs are too high

The following measures reduce costs. The most effective measures are listed first.

1. Check the table ["Why did we pay?"](pages.md#why-did-we-pay). It shows the reason for the use of paid models.
2. Configure the roots to start on local models. Use paid models only as fallbacks.
3. Enable the [cache](routing.md#answers-from-the-cache) for requests that are repeated.
4. Send less urgent requests with the [urgency](routing.md#urgency-of-a-request) `today` or `whenever`.
5. Limit the length of replies, and switch off reasoning where it is not necessary.

A [budget](routing.md#budgets) limits the maximum cost. It does not remove the cause of high costs.
