# 40 - Development

## Layout

| Folder or file | Content |
|---|---|
| `core/` | The Coolify API client and the log formatting, with no Minecraft dependency. Its tests run against a fake HTTP server. |
| `plugin/` | The Paper plugin. The jar is `plugin/build/libs/CoolifyBridge.jar`. `plugin.yml` and `config.yml` are in `src/main/resources/`. |
| `server/config/` | `bukkit.yml` and `config/paper-global.yml`, copied into the server directory at every start |
| `ci/` | The smoke test (`smoke.sh`) and the fake Coolify API (`mock_coolify.py`) |
| `Dockerfile`, `docker-compose.yml` | The image and the way to run it |
| `.github/workflows/build.yml` | GitHub Actions: build and tests, smoke test, Docker build |
| `documentation/` | This documentation |

## Build and check

See [20 - Verify](20-verify.md).

## Rules

The rules for contributors, and for Claude, are in `CLAUDE.md`.
