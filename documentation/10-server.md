# 10 - The server image

## What it is

A small [Paper](https://papermc.io) server, with the CoolifyBridge plugin, so that players join with a normal, unmodded Minecraft client. The `Dockerfile` has two stages:

1. Gradle (JDK 25) builds the plugin jar.
2. The [`itzg/minecraft-server`](https://github.com/itzg/docker-minecraft-server) image (`java25`) gets the jar in `/plugins/` and the files of `server/config/` in `/config/`.

The `Dockerfile` sets no environment variable: the server settings (Paper, flat world, memory, ...) are in `docker-compose.yml`, so run the image through it ([30](30-docker-compose.md)). Running the image alone with `docker run` was not tried and would give a default world.

## Variables

| Variable | Required | Default | Role |
|---|---|---|---|
| `COOLIFY_TOKEN` | yes | | The Coolify API token ([01](01-coolify-api.md)). Mark it as **secret** and lock it. |
| `EULA` | yes | | `true`, to accept the [Minecraft EULA](https://aka.ms/MinecraftEULA). The server does not start without it. |
| `OPS` | no | | Your Minecraft username, so you are an operator (all `coolify.*` permissions by default). Comma-separated for several. |
| `WHITELIST` | no | | Usernames allowed to join, comma-separated. |
| `ENABLE_WHITELIST` | no | `true` | The whitelist is on by default, so add yourself to `WHITELIST`. |
| `COOLIFY_URL` | no | `http://coolify:8080` | Coolify's internal address ([02](02-links.md)). |
| `VERSION` | no | `LATEST` | Minecraft version: the latest version Paper supports. The plugin needs 26.3 or later. |
| `MAX_PLAYERS` | no | `5` | |
| `MOTD` | no | `Coolify control room` | Server description. |
| `TZ` | no | `Europe/Paris` | Time zone. |

Everything else in the compose file (`TYPE`, `LEVEL_TYPE`, memory, distances, ...) is fixed on purpose: see Tuning below.

## What is rewritten at every start

The `minecraft-data` volume survives redeploys, so the compose file makes the environment (and the files in `server/config/`) overwrite what the volume holds at each start:

| File in the volume | Rebuilt from | How |
|---|---|---|
| `eula.txt` | `EULA` | The `Dockerfile` deletes it before the image starts, and the image writes it back. Changing `EULA` and redeploying is enough. |
| `server.properties` | The env vars (`MOTD`, `VERSION`, `MAX_PLAYERS`, ...) | The image's default (`OVERRIDE_SERVER_PROPERTIES=true`). |
| `ops.json` | `OPS` | `EXISTING_OPS_FILE=SYNCHRONIZE`. The default merges, so a removed name would stay an operator. |
| `whitelist.json` | `WHITELIST` | `EXISTING_WHITELIST_FILE=SYNCHRONIZE`, same reason. |
| `bukkit.yml`, `config/paper-global.yml` | `server/config/` | `SYNC_SKIP_NEWER_IN_DESTINATION=false`. By default the image skips a file when the copy in the volume is newer, and Paper rewrites these files. |

Not covered: the world, `plugins/CoolifyBridge/config.yml`, and any in-game change made outside these files.

## Tuning

The server targets about **1 vCPU and 2 GB of RAM** (`cpus: 1`, `mem_limit: 2g`):

| Setting | Value | Why |
|---|---|---|
| Java heap | 512 MB to 1 GB (`INIT_MEMORY`, `MAX_MEMORY`) | Leaves room under the 2 GB limit for the JVM's own memory. |
| View and simulation distance | 4 chunks | Fewer chunks loaded and ticked. |
| World | Flat: bedrock + smooth stone, biome `minecraft:the_void`, no structures | No terrain, trees or water to generate. |
| Nether | Off (`misc.enable-nether: false` in `server/config/config/paper-global.yml`) | Since Paper 26.x, `allow-nether` in `server.properties` is no longer read on a new server. Paper logs a warning that this file has no `_version`; that is expected. |
| End | Off (`allow-end: false` in `server/config/bukkit.yml`) | |
| Mobs | Peaceful, no animals, monsters or villagers | |
| Game mode | Creative | To build the control room. |
| Gamerules | No mob spawning, weather, day/night cycle (fixed at noon) or random ticks | Set by the plugin at start (`tune-worlds`, [13](13-configuration.md)). |
| RCON | Off | Not needed. |

These settings only apply when the world is created. To change the world type later, delete the `minecraft-data` volume (this deletes the world).

## Healthcheck

The image's own `mc-health`, which pings the server, every 30 seconds, after a 3-minute start period. Three failures in a row mark the container `unhealthy`.

## Check

```bash
docker logs <container> | grep -E "CoolifyBridge|Coolify"
```

You should see `Using Coolify at …` and then `Connected to Coolify <version>`.
