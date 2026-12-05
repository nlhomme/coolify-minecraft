# 01 - The Coolify API

## Enable API access

In Coolify, open **Settings → Advanced** and enable **API Access**. If you restrict **Allowed IPs**, add the Docker subnet of the server container.

## Create the token

Go to **Keys & Tokens → API tokens** and create a token with:

| Ability | Needed for |
|---|---|
| `read` | Listing resources and their status, listing deployments |
| `deploy` | Buttons (redeploy), levers (start and stop), `/coolify start\|stop\|restart` |
| `read:sensitive` | Runtime logs and deployment logs. Without it, Coolify hides logs, and the plugin says so. |

`write` and `delete` are not needed. Logs can contain secrets, so only give the `coolify.logs` permission to people who may read them ([12](12-commands.md)).

The token goes in the `COOLIFY_TOKEN` environment variable of the server, marked as **secret** ([31](31-coolify-hosting.md)). Never put it in a file, a log line or a chat message.

## The API calls

| Feature | Coolify API v1 call |
|---|---|
| Status | `GET /resources` every `poll-seconds`, plus `GET /deployments` (running deployments) |
| Redeploy | `POST /deploy?uuid=…&force=…`, then `GET /deployments/{uuid}` until it ends, and the player gets the result in chat |
| Start, stop, restart | `POST /{applications\|services\|databases}/{uuid}/{start\|stop\|restart}` |
| Deployments | `GET /deployments/applications/{uuid}?take=5` and `GET /deployments/{uuid}` |
| Runtime logs | `GET /{applications\|databases}/{uuid}/logs?lines=…`, `GET /services/{uuid}/logs?sub_service_name=…` |

These were checked against Coolify's `openapi.yaml` and `routes/api.php` on the `v4.x` branch in December 2026. An older Coolify may lack some of them.

## Check

At start, the server logs `Connected to Coolify <version>` when the token and the address work. Otherwise see [21 - Troubleshooting](21-troubleshooting.md).
