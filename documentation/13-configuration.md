# 13 - Configuration

`plugins/CoolifyBridge/config.yml`, in the `minecraft-data` volume. The default file is `plugin/src/main/resources/config.yml`, copied on the first start. This file is **not** rewritten at every start ([10](10-server.md#what-is-rewritten-at-every-start)): edit it in the volume and run `/coolify reload`.

| Key | Default | |
|---|---|---|
| `coolify.url` | `http://coolify:8080` | Used when `COOLIFY_URL` is not set |
| `poll-seconds` | `10` | How often resources are refreshed (minimum 5) |
| `cooldowns.deploy-seconds` | `15` | Between two redeploys of the same resource |
| `cooldowns.power-seconds` | `10` | Between two start/stop/restart of the same resource |
| `lever-hold-seconds` | `120` | How long a lever keeps its new position while Coolify starts or stops the resource |
| `logs.chat-lines` | `15` | Runtime log lines in chat |
| `logs.book-lines` | `300` | Runtime log lines fetched for a book |
| `logs.book-max-pages` | `50` | Books keep the last pages (at most 100) |
| `tune-worlds` | `true` | Set the quiet gamerules at start |
| `auto-build` | `true` | Build a panel for every resource without a bound block. A resource whose bound blocks you all removed gets a new panel, so turn this off if you build your own. |

The token is never in this file: it only comes from `COOLIFY_TOKEN`.

Bindings are stored next to it, in `plugins/CoolifyBridge/bindings.yml`.
