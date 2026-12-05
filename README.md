# coolify-minecraft

See and control your [Coolify](https://coolify.io) resources from inside Minecraft.

This repository holds **CoolifyBridge**, a [Paper](https://papermc.io) server plugin, and a `docker-compose.yml` that runs a small Paper server with the plugin on Coolify itself. Players join with a normal, unmodded Minecraft client.

| In the world | What it does |
|---|---|
| **Button** | Redeploys the resource (`POST /deploy`). |
| **Lever** | ON starts the resource, OFF stops it. It also follows the real state, so a stop done in the Coolify UI flips it. |
| **Any block** (wool, glass, …) | Becomes a status lamp: lime = running, yellow = deploying or starting, orange = unhealthy, red = stopped, gray = unknown. |
| **Sign** | Shows the resource name and status. |
| **Lectern** | Opens a book with the latest deployment log (applications). Sneak + right-click for the runtime logs. For services and databases it opens the runtime logs. |

Chat commands list the resources with clickable `[logs]`, `[deployments]` and `[deploy]` links. Logs open as written books.

The token lives only in an environment variable of the server. Players never see it, and the plugin never writes it to a file.

## Setup on Coolify

### 1. Enable API access

In Coolify, open **Settings → Advanced** and enable **API Access**. If you restrict **Allowed IPs**, add the Docker subnet of the server container.

### 2. Create an API token

Go to **Keys & Tokens → API tokens** and create a token with:

| Ability | Needed for |
|---|---|
| `read` | Listing resources and their status, listing deployments |
| `deploy` | Buttons (redeploy), levers (start and stop), `/coolify start\|stop\|restart` |
| `read:sensitive` | Runtime logs and deployment logs. Without it, Coolify hides logs, and the plugin says so. |

`write` and `delete` are not needed. Logs can contain secrets, so only give the `coolify.logs` permission to people who may read them.

### 3. Create the resource

Create a new resource from this repository with the **Docker Compose** build pack. Coolify builds the image from the `Dockerfile`: the first stage builds the plugin with Gradle, the second adds it to the [`itzg/minecraft-server`](https://github.com/itzg/docker-minecraft-server) image (Java 25).

### 4. Environment variables

| Variable | Required | Value |
|---|---|---|
| `COOLIFY_TOKEN` | Yes | The token from step 2. Mark it as **secret** and lock it. |
| `EULA` | Yes | `true`, to accept the [Minecraft EULA](https://aka.ms/MinecraftEULA). The server does not start without it. The image regenerates `/data/eula.txt` from this value at every start, so changing it and redeploying is enough. |
| `OPS` | No | Your Minecraft username, so you are an operator (all `coolify.*` permissions by default). Comma-separated for several. |
| `WHITELIST` | No | Usernames allowed to join, comma-separated. The whitelist is on by default (`ENABLE_WHITELIST=true`), so add yourself here. |
| `COOLIFY_URL` | No | Default `http://coolify:8080`, Coolify's internal address. |
| `VERSION` | No | Minecraft version, default `LATEST` (the latest version Paper supports). The plugin needs 26.3 or later. |
| `MAX_PLAYERS` | No | Default `5`. |
| `MOTD`, `TZ` | No | Server description, default `Coolify control room`; time zone, default `Europe/Paris`. |

### 5. Connect to the Coolify network

In the resource's **Advanced** section, under **Docker compose**, set **Predefined network** to **Connect to predefined network**, then redeploy. Without it, the server cannot resolve `coolify:8080` and the plugin logs `Coolify did not answer`.

### 6. Open the port

The compose file publishes the Minecraft port `25565/tcp` on the host. Minecraft is not HTTP, so it does not go through Coolify's proxy: open `25565/tcp` in the host firewall and connect to `<host-ip>:25565` (or a DNS name pointing at the host).

### 7. Build your control room

Join the server. The plugin builds the control room by itself: for each Coolify resource that has no bound block, it builds a 3x3 panel in front of the world spawn (5 panels per row, rows going north) and binds every block of it:

```
 lamp    lamp    lamp        status lamps: lime, yellow, orange, red or gray
 lever   sign    button      start/stop, name and status, redeploy
 brick   lectern brick       logs
```

Walk north from the spawn to find them. The panels appear a few seconds after the first refresh, and every new Coolify resource gets one later. `/coolify build` builds the missing panels on demand and `/coolify rebuild` clears the whole grid and builds it again (admin). Set `auto-build: false` in `config.yml` to turn this off.

You can also bind your own blocks anywhere:

```
/coolify list                 resources and their status
/coolify bind web-app         while looking at a button, lever, lectern, sign or any block
```

Resources are named by their Coolify name in lower case with spaces as dashes (tab completion lists them), or by UUID.

### Env vars and repo files win at every start

The `minecraft-data` volume survives redeploys, so the compose file makes the environment (and the files in `server/config/`) overwrite what the volume holds at each start:

| File in the volume | Rebuilt from | How |
|---|---|---|
| `eula.txt` | `EULA` | The `Dockerfile` deletes it before the image starts, and the image writes it back. |
| `server.properties` | The env vars (`MOTD`, `VERSION`, `MAX_PLAYERS`, ...) | The image's default (`OVERRIDE_SERVER_PROPERTIES=true`). |
| `ops.json` | `OPS` | `EXISTING_OPS_FILE=SYNCHRONIZE`. The default merges, so a removed name would stay an operator. |
| `whitelist.json` | `WHITELIST` | `EXISTING_WHITELIST_FILE=SYNCHRONIZE`, same reason. |
| `bukkit.yml`, `config/paper-global.yml` | `server/config/` | `SYNC_SKIP_NEWER_IN_DESTINATION=false`. By default the image skips a file when the copy in the volume is newer, and Paper rewrites these files. |

Not covered: the world, `plugins/CoolifyBridge/config.yml`, and any in-game change made outside these files.

## Server tuning

The server targets about **1 vCPU and 2 GB of RAM** (`cpus: 1`, `mem_limit: 2g` in the compose file):

| Setting | Value | Why |
|---|---|---|
| Java heap | 512 MB to 1 GB (`INIT_MEMORY`, `MAX_MEMORY`) | Leaves room under the 2 GB limit for the JVM's own memory. |
| View and simulation distance | 4 chunks | Fewer chunks loaded and ticked. |
| World | Flat: bedrock + smooth stone, biome `minecraft:the_void`, no structures | No terrain, trees or water to generate. |
| Nether | Off (`misc.enable-nether: false` in `server/config/config/paper-global.yml`) | Since Paper 26.x, `allow-nether` in `server.properties` is no longer read on a new server. Paper logs a warning that this file has no `_version`; that is expected. |
| End | Off (`allow-end: false` in `server/config/bukkit.yml`) | |
| Mobs | Peaceful, no animals, monsters or villagers | |
| Game mode | Creative | To build the control room. |
| Gamerules | No mob spawning, weather, day/night cycle (fixed at noon) or random ticks | Set by the plugin at start (`tune-worlds` in `config.yml`). |
| RCON | Off | Not needed. |

These settings only apply when the world is created. To change the world type later, delete the `minecraft-data` volume (this deletes the world).

The container healthcheck is the image's own `mc-health`, which pings the server.

## Commands and permissions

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

`/cf` is an alias of `/coolify`. All permissions default to operators; `coolify.admin` includes the others. Bound blocks cannot be broken, burnt or blown up; an admin removes one with `/coolify unbind` or by breaking it while sneaking.

Clicking `[deploy]` in chat only fills in the command, so a redeploy always needs Enter. A button can redeploy the same resource at most every 15 seconds, and a lever can act every 10 seconds.

## Configuration

`plugins/CoolifyBridge/config.yml` in the `minecraft-data` volume:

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

Bindings are stored in `plugins/CoolifyBridge/bindings.yml`.

The plugin logs every redeploy, start and stop with the player's name in the server console, which shows in the resource's logs in Coolify.

## How it talks to Coolify

| Feature | Coolify API v1 call |
|---|---|
| Status | `GET /resources` every `poll-seconds`, plus `GET /deployments` (running deployments) |
| Redeploy | `POST /deploy?uuid=…&force=…`, then `GET /deployments/{uuid}` until it ends, and the player gets the result in chat |
| Start, stop, restart | `POST /{applications\|services\|databases}/{uuid}/{start\|stop\|restart}` |
| Deployments | `GET /deployments/applications/{uuid}?take=5` and `GET /deployments/{uuid}` |
| Runtime logs | `GET /{applications\|databases}/{uuid}/logs?lines=…`, `GET /services/{uuid}/logs?sub_service_name=…` |

These were checked against Coolify's `openapi.yaml` and `routes/api.php` on the `v4.x` branch in December 2026. An older Coolify may lack some of them.

## Development

The build needs JDK 25.

```
./gradlew build                  # unit tests of the API client, and the plugin jar
ci/smoke.sh 26.3                 # boots a real Paper server with a fake Coolify API
```

- `core/`: the Coolify API client and the log formatting, with no Minecraft dependency. Its tests run against a fake HTTP server.
- `plugin/`: the Paper plugin. The jar is `plugin/build/libs/CoolifyBridge.jar`.
- `ci/`: the smoke test used by GitHub Actions. It downloads Paper, starts it with the plugin and `ci/mock_coolify.py`, runs `/coolify` commands from the console and checks the output.

## Limits

- Not yet tried against a live Coolify instance; the API calls follow Coolify's source and OpenAPI spec.
- A written book page holds about 14 lines of about 19 characters. The plugin wraps logs to that size, so long log lines take several lines. The exact fit depends on the characters.
- "Deploying" (yellow) comes from Coolify's running deployments, matched by application name, and from the deployments started by the plugin.
- A lever cannot tell "stopped on purpose" from "crashed": both read as stopped (OFF).
