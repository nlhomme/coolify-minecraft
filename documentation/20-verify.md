# 20 - Verify

The build needs JDK 25.

```bash
./gradlew build                  # unit tests of the API client, and the plugin jar
ci/smoke.sh 26.3                 # boots a real Paper server with a fake Coolify API
```

`ci/smoke.sh` needs `curl`, `jq`, `python3` and Java, and the jar built by the first command. It downloads Paper into `run/` and exits non-zero if a check fails. GitHub Actions runs both, then builds the Docker image (`.github/workflows/build.yml`).

## What is checked

| Piece | Checks |
|---|---|
| API client (`core/`) | Unit tests against a fake HTTP server |
| Plugin | On a real Paper server: it enables, connects to the fake Coolify, `/coolify list`, `/coolify logs`, `/coolify deploy` and `/coolify start` work from the console, the token is sent, no error while enabling, the Nether and the End are not loaded |
| Docker image | It builds (CI) |

## What is not checked

- The compose file and the rewrite at every start ([10](10-server.md#what-is-rewritten-at-every-start)): the smoke test copies `server/config/` and writes its own `server.properties`.
- Blocks in the world (panels, lever, button, lectern): the smoke test uses console commands only, with no player.
- A real Coolify instance: the smoke test talks to `ci/mock_coolify.py`.

## When to run it

After any change to the plugin, the API client, `server/config/`, the Dockerfile or the compose file.
