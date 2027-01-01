# How a request came

> Format: see [Feature enhancements README](../../README.md)

**Status:** built

The gateway passes on `X-Forwarded-For` and `X-Forwarded-Proto` as Caddy sends them. Until now it removed them, as Spring does unless a proxy is trusted.

The AI hub needs both: it can insist on HTTPS for an application, and it makes an address wait that tries wrong keys. Without the headers, the first had no
effect, and the second counted the wrong keys of all devices together.

- **Only Caddy is trusted**, as `127.0.0.1`. Caddy replaces what a caller puts into these headers.
- **Spring's own additions are off.** They remove an address that isn't a trusted proxy, and add the scheme between Caddy and the gateway, which is always `http`.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Built |
