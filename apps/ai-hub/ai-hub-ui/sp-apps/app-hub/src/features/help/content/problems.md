# When something is wrong

Alerts, common problems, and what to do about them.

## Alerts of the hub

What the hub reports to Aster, and how to react. Aster shows alerts behind the bell :bi-bell:, and mails errors at once and warnings in the daily summary.

| Alert | Severity | What to do |
|---|---|---|
| The AI hub sends nothing, because its audit can't be stored | Critical | Make space on the disk, or [prune](pages.md#pruning). Sending goes on by itself |
| … can't be used | Error | Read the reason. A gateway: is it running, is its key right, is there credit left? A model: is it still installed? Then press **Release** on [:bi-activity: Live](/live) |
| The AI budget of … is spent | Error | Raise the budget, or wait for the next day or month |
| The AI key of … was sent over HTTP | Error | Correct the program's address, and replace its [key](pages.md#keys) |
| Space for the audit of the AI hub runs out | Warning, or error in the last days | [Prune](pages.md#pruning) old content |
| The AI budget of … is nearly spent | Warning | At 80%. Look at ["Why did we pay?"](pages.md#why-did-we-pay) |
| Most requests to … fail | Warning | At least half of 10 or more in an hour. Open one in the [:bi-list-check: audit](/audit) |
| Jobs for 'now' have been waiting for more than 10 minutes | Warning | See [Jobs are waiting and nothing happens](#jobs-are-waiting-and-nothing-happens) |
| The daily limit of … is reached | Info | Usually nothing. It ends at midnight UTC |

An alert ends by itself when its cause does. Only the one about a key sent over HTTP doesn't.

## Jobs are waiting and nothing happens

Look at the list Waiting on [:bi-activity: Live](/live). Each job says which model it waits for, and why.

| It says | Cause | What to do |
|---|---|---|
| Nothing but the model | The model is busy | Wait. Or allow more at the same time, if the server can take it |
| budget spent | Only a paid model is left | Raise the budget, or add a local or free fallback for **Budget spent** |
| daily limit | The model is used up for today | Add a fallback, or wait until midnight UTC |
| not reachable | The gateway is down | Start it. The hub notices within a minute |
| passed through | An operator did that, and there is no fallback | Press **Use again** |
| needed today, needed whenever | The job avoids paid models | Nothing. That is what the program asked for |

- A red line at the top of Live means that nothing is sent at all, because the audit can't be stored.
- Is the application switched on? The jobs of one that is off wait too.

## A job has failed

Open it in the [:bi-list-check: audit](/audit), and read the column Outcome from top to bottom.

| Outcome | Usual remedy |
|---|---|
| No complete reply in … seconds | Give the model more seconds, let it reason less, or ask for less at once |
| The reply was cut off at the limit for its length | Raise "Tokens of a reply, at most" |
| The reply doesn't follow the schema, or isn't JSON | Let the model be held to the schema, simplify the schema, or name a stronger model as the fallback for **Bad reply** |
| The model isn't installed on the server | Correct "Its name at the gateway", or install the model |
| OpenRouter refused the key | Store the right key for the gateway |
| The credit at OpenRouter is used up | Top it up, then press **Release** |
| No model is left that may answer it | The routing was changed while the job waited |

If one failure shouldn't end a job, give the model [fallbacks](pages.md#fallbacks).

## A program can't connect

What to check, in this order.

1. **Does it reach the server?** Open `http://<server>/ai/v1/Usage` in a browser on the same machine. "Send a key…" is a good sign: the hub is there.
2. **401:** the key is wrong or revoked. Look for spaces or line breaks that were copied with it.
3. **403:** the message says whether the application is off, or must use HTTPS.
4. **404, no root:** the program names a root that the application doesn't have. Capitals count.
5. **An error about a certificate:** with HTTPS, the program must trust Aster's certificate authority. Java programs have a list of their own. Or use the HTTP address, if the data allows it.
6. **429 after many wrong keys:** wait a minute.

Then compare the program's request with the example on the page of its [:bi-key: application](/applications).

## Answers are slow

Where the time goes, and how to save some.

- **Waiting or working?** On [:bi-activity: Live](/live), a job is either under Waiting or under In flight.
- **Much waiting:** too much work for the model. Let the root start on a second model, or send less urgent work with `when` as `today`.
- **Much working:** switch reasoning off, limit the length of replies, send smaller images, or choose a smaller model.
- **The first answer after a pause is slow:** Ollama loads the model into memory first.
- **Several models on one server** compete for memory. Using fewer is often faster.

## It costs too much

Five steps, the most effective first.

1. Read ["Why did we pay?"](pages.md#why-did-we-pay), which names the cause for each application.
2. Let roots start on local models, and use paid ones only as fallbacks.
3. Switch on the [cache](routing.md#answers-from-the-cache) for questions that come again.
4. Send what can wait with [when](routing.md#now-today-or-whenever) as `today` or `whenever`.
5. Limit "Tokens of a reply, at most", and reasoning.

A [budget](routing.md#budgets) is the safety net, not the remedy.
