# 21 - Troubleshooting

The first move is to read the container's logs: `docker logs <container>`, or the **Logs** tab in Coolify.

## The plugin does not start

| Message | Cause | Fix |
|---|---|---|
| `COOLIFY_TOKEN is not set. …The plugin is disabled.` | The variable is missing or empty | Set it ([01](01-coolify-api.md)). It must be available **at runtime**; a build-only variable does not reach the container. |
| The container stops at once, or Compose refuses to start | `EULA` is missing (`${EULA:?}` in the compose file) or not `true`. The exact message of the image was not checked. | Set `EULA=true` and redeploy ([10](10-server.md)). |

## Coolify does not answer

Messages come from the log (`Cannot reach Coolify yet: …`, `Cannot refresh resources: …`) and from chat:

| Message | Cause | Fix |
|---|---|---|
| `Coolify did not answer. Check COOLIFY_URL and the network.` | The container cannot reach Coolify | Connect it to the predefined network and check `COOLIFY_URL` ([02](02-links.md)) |
| `HTTP 401 … The token was rejected.` | Wrong or deleted token | Create a new one ([01](01-coolify-api.md)) |
| `HTTP 403 … Forbidden: the token lacks an ability, API access is off, or this IP is not allowed.` | One of the three | Enable API access, add the abilities, add the container's subnet to Allowed IPs ([01](01-coolify-api.md)) |
| `HTTP 404 … Not found.` | The resource or the endpoint does not exist, often an older Coolify | See [01](01-coolify-api.md#the-api-calls) |

## Nothing appears in the world

- **No panels**: `auto-build` may be `false` ([13](13-configuration.md)), the first refresh may not have run yet (a few seconds), or every resource already has a bound block. Try `/coolify build`. The log says `No free place left to build a panel for …` when the grid is full.
- **You cannot join**: the whitelist is on by default. Add your name to `WHITELIST` and redeploy. Check that port `25565/tcp` is open on the host ([02](02-links.md)).
- **Commands are refused**: you need the permission of the command; set `OPS` to be an operator ([12](12-commands.md)).
- **A lamp stays gray**: the status is unknown. Check `Cannot refresh resources` in the log.

## Logs show nothing or say Coolify hid them

`Coolify hid this log: the token needs the read:sensitive ability.` Add the ability to the token ([01](01-coolify-api.md)).

## A setting changes back, or does not apply

- A change made in `server.properties`, `ops.json`, `whitelist.json`, `bukkit.yml` or `paper-global.yml` inside the volume is overwritten at the next start: change the variable or the file in the repository instead ([10](10-server.md#what-is-rewritten-at-every-start)).
- The world settings only apply when the world is created ([10](10-server.md#tuning)).

## The container is `unhealthy`

`mc-health` could not ping the server three times in a row. Start-up has a 3-minute grace period. Read the logs, then restart the container.
