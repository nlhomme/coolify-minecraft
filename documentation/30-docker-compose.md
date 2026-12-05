# 30 - Run with Docker Compose

`docker-compose.yml` is the supported way to run the server: it builds the image from the `Dockerfile` and carries every server setting. It defines one service, `minecraft`, and one volume, `minecraft-data` (the world, the plugin's files and the server's files).

## Run on your own machine

```bash
export COOLIFY_TOKEN=...        # the token, see 01
export EULA=true
export COOLIFY_URL=http://<coolify-address>:8080
docker compose up -d --build
```

This was not tried outside Coolify. The default `COOLIFY_URL` (`http://coolify:8080`) only resolves on Coolify's network ([02](02-links.md)).

To stop: `docker compose down`. Add `-v` to delete the world too.

## What the file sets

| Group | Variables | Documented in |
|---|---|---|
| Coolify | `COOLIFY_TOKEN` (required), `COOLIFY_URL` | [01](01-coolify-api.md), [02](02-links.md) |
| Server | `EULA` (required), `OPS`, `ENABLE_WHITELIST`, `WHITELIST`, `VERSION`, `MAX_PLAYERS`, `MOTD`, `TZ` | [10](10-server.md) |
| Rewrite at every start | `COPY_CONFIG_DEST`, `SYNC_SKIP_NEWER_IN_DESTINATION`, `EXISTING_OPS_FILE`, `EXISTING_WHITELIST_FILE` | [10](10-server.md#what-is-rewritten-at-every-start) |
| Footprint and world | `INIT_MEMORY`, `MAX_MEMORY`, `VIEW_DISTANCE`, `SIMULATION_DISTANCE`, `ENABLE_RCON`, `LEVEL_TYPE`, `GENERATOR_SETTINGS`, `GENERATE_STRUCTURES`, `SPAWN_*`, `DIFFICULTY`, `MODE`, `SPAWN_PROTECTION` | [10](10-server.md#tuning) |

Also: the port `25565:25565`, `restart: unless-stopped`, `mem_limit: 2g`, `cpus: 1` and the `mc-health` healthcheck.

`COOLIFY_TOKEN` and `EULA` use `${VAR:?}`: Compose refuses to start when they are missing.
