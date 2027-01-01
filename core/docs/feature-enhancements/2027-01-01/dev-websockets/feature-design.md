# WebSockets in development

> Format: see [Feature enhancements README](../../README.md)

**Status:** built

`dev-gateway.mjs` passes on WebSockets to the application's server, as the real gateway does. The AI hub is the first application that needs it.

- **The same rules as for other requests**: the access of `app.json`, and the headers with the user.
- **Only from pages on this machine.** The stand-in takes everybody for the operator, and browsers let any page open a WebSocket to any address. So the `Origin`
  must be `localhost` or `127.0.0.1`.
- `ng serve` passes them on only with `"ws": true` in the proxy's configuration.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Built |
