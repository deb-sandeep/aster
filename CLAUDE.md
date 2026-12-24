# CLAUDE.md

Aster hosts home applications behind one gateway. Read `docs/design.md` before
changing structure, the gateway-app contract or core.

## Public repository

Never put hostnames, IP or MAC addresses, user names, home folder paths, secrets
or real data in tracked files. Real configuration lives outside the repository;
only `config.example/` templates are tracked.

## Development machine

- Run every Java, Maven, Node and npm command through `core/scripts/aster-env`. Never change the
  machine's default versions or install global packages: other projects depend on them.
- Only touch database schemas named `aster_*`.
- SQL must run on both MySQL 8.4 and MariaDB. See section 9 of `docs/design.md`.

## Feature enhancements

Follow `docs/feature-enhancements-guide.md`. Core, gateway and each application
keep their own records under `<scope>/docs/feature-enhancements/`. Record a feature
in the scope it changes, and add it to that scope's `feature-list.md`.
