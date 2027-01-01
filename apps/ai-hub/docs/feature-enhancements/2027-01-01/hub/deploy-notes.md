# AI hub: deploy notes

> Format: see [Feature enhancements README](../../README.md)

What a new server needs besides [the first deployment](../../../../../../gateway/gateway-ui/sp-apps/app-admin/src/features/docs/content/contract.md#the-first-deployment).
Done on 2027-01-01.

## Before

Gateway 1.5.1 or later. Earlier ones don't tell the hub whether a request came with HTTPS, so "Only HTTPS" has no effect.

## Caddy

Add this to the block of port 80, before its last `handle`:

```
handle_path /ai/v1/* {
    rewrite * /api/ai-hub/v1{uri}
    reverse_proxy 127.0.0.1:9000
}
```

Add the same to the HTTPS site, and put its `reverse_proxy` into a `handle { }` after it. Validate the file with `caddy validate` and restart Caddy.

## After

1. On the page **Gateways and models**, add the gateways, OpenRouter's key and the models. `http://localhost:11434` is Ollama on the same server.
2. Add `aster_ai_hub` to `home-backup.database.servers.aster.databases` and restart home-backup.
3. On the page **Applications**, add each program that will use the hub, and make its key.

The traffic in `data/ai-hub/traffic/` isn't backed up, on purpose.

## Checks

| Request | Answer |
|---|---|
| `http://<server>/ai/v1/Usage` with a key | 200 |
| The same without a key | 401 |
| The same with HTTPS and a key | 200 |
| With HTTP, when the application has "Refuse its key on the address without encryption" | 403, and an alert |
| `http://<server>/` | Still leads to HTTPS |
