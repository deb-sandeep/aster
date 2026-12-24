# CLAUDE.md

Aster hosts home applications behind one gateway. Read `docs/design.md` before
changing structure, the gateway-app contract or core.

## Public repository

Never put hostnames, IP or MAC addresses, user names, home folder paths, secrets
or real data in tracked files. Real configuration lives outside the repository;
only `config.example/` templates are tracked.

## Feature enhancements

Follow `docs/feature-enhancements-guide.md`. Core, gateway and each application
keep their own records under `<scope>/docs/feature-enhancements/`. Record a feature
in the scope it changes, and add it to that scope's `feature-list.md`.
