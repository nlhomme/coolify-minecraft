# 11 - The plugin in the world

## What the blocks do

CoolifyBridge is a Paper plugin. Resources are shown and controlled with ordinary blocks:

| In the world | What it does |
|---|---|
| **Button** | Redeploys the resource (`POST /deploy`). |
| **Lever** | ON starts the resource, OFF stops it. It also follows the real state, so a stop done in the Coolify UI flips it. |
| **Any block** (wool, glass, …) | Becomes a status lamp: lime = running, yellow = deploying or starting, orange = unhealthy, red = stopped, gray = unknown. |
| **Sign** | Shows the resource name and status. |
| **Lectern** | Opens a book with the latest deployment log (applications). Sneak + right-click for the runtime logs. For services and databases it opens the runtime logs. |

Chat commands list the resources with clickable `[logs]`, `[deployments]` and `[deploy]` links ([12](12-commands.md)). Logs open as written books.

## The control room builds itself

Join the server. For each Coolify resource that has no bound block, the plugin builds a 3x3 panel in front of the world spawn (5 panels per row, rows going north) and binds every block of it:

```
 lamp    lamp    lamp        status lamps: lime, yellow, orange, red or gray
 lever   sign    button      start/stop, name and status, redeploy
 brick   lectern brick       logs
```

Walk north from the spawn to find them. The panels appear a few seconds after the first refresh, and every new Coolify resource gets one later.

- `/coolify build` builds the missing panels on demand.
- `/coolify rebuild` clears the whole grid and builds it again.
- `auto-build: false` in `config.yml` turns the automatic build off ([13](13-configuration.md)).

## Bind your own blocks

```
/coolify list                 resources and their status
/coolify bind web-app         while looking at a button, lever, lectern, sign or any block
```

Resources are named by their Coolify name in lower case with spaces as dashes (tab completion lists them), or by UUID. Bindings are stored in `plugins/CoolifyBridge/bindings.yml`.

## Rules to know

- Bound blocks cannot be broken, burnt or blown up. An admin removes one with `/coolify unbind` or by breaking it while sneaking.
- Clicking `[deploy]` in chat only fills in the command, so a redeploy always needs Enter.
- A button can redeploy the same resource at most every 15 seconds, and a lever can act every 10 seconds (`cooldowns.*`, [13](13-configuration.md)).
- The plugin logs every redeploy, start and stop with the player's name in the server console, which shows in the resource's logs in Coolify.

## Limits

- A written book page holds about 14 lines of about 19 characters. The plugin wraps logs to that size, so long log lines take several lines. The exact fit depends on the characters.
- "Deploying" (yellow) comes from Coolify's running deployments, matched by application name, and from the deployments started by the plugin.
- A lever cannot tell "stopped on purpose" from "crashed": both read as stopped (OFF).

## Check

Join the server as an operator: panels appear in front of the spawn, with lamps matching the status shown in Coolify. If none appear, see [21 - Troubleshooting](21-troubleshooting.md).
