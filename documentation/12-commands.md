# 12 - Commands and permissions

## Commands

| Command | Permission | |
|---|---|---|
| `/coolify list` | `coolify.view` | Resources with status and clickable actions |
| `/coolify deployments <app>` | `coolify.view` | Latest 5 deployments, each with a `[log]` link |
| `/coolify deploylog <deployment-uuid>` | `coolify.logs` | A deployment log as a book |
| `/coolify logs <resource> [part]` | `coolify.logs` | Last runtime log lines in chat. For a service, `part` is one of its applications or databases; links to the other parts are shown. |
| `/coolify book <resource> [part]` | `coolify.logs` | Runtime logs as a book |
| `/coolify deploy <resource> [force]` | `coolify.deploy` | Redeploy; `force` rebuilds without cache |
| `/coolify start\|stop\|restart <resource>` | `coolify.power` | |
| `/coolify build` | `coolify.admin` | Build a panel for every resource without a bound block |
| `/coolify rebuild` | `coolify.admin` | Remove every panel of the grid in front of the spawn (blocks and bindings) and build them again. Bound blocks elsewhere are kept. |
| `/coolify bind <resource>` | `coolify.admin` | Bind the block you look at |
| `/coolify unbind`, `/coolify info` | `coolify.admin`, `coolify.view` | Remove or inspect the binding of the block you look at |
| `/coolify reload` | `coolify.admin` | Reload `config.yml` and `bindings.yml` |

`/cf` is an alias of `/coolify`.

## Permissions

| Permission | Gives |
|---|---|
| `coolify.view` | List resources and deployments, use status signs |
| `coolify.logs` | Read deployment and runtime logs. Logs can contain secrets: give it only to people who may read them. |
| `coolify.deploy` | Redeploy (buttons, `/coolify deploy`) |
| `coolify.power` | Start, stop, restart (levers, `/coolify start\|stop\|restart`) |
| `coolify.admin` | Bind, unbind, build, reload. Includes the four above. |

All permissions default to operators (`OPS`, [10](10-server.md)). They are declared in `plugin/src/main/resources/plugin.yml`.
