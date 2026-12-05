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

## Quick start on Coolify

1. Enable **API Access** in Coolify and create a token with `read`, `deploy` and `read:sensitive` ([01](documentation/01-coolify-api.md)).
2. Create a resource from this repository with the **Docker Compose** build pack.
3. Set `COOLIFY_TOKEN` (secret), `EULA=true`, and your username in `OPS` and `WHITELIST` ([10](documentation/10-server.md#variables)).
4. Set **Predefined network** to **Connect to predefined network** and redeploy ([02](documentation/02-links.md)).
5. Open `25565/tcp` on the host firewall and join `<host-ip>:25565`. The control room builds itself in front of the spawn ([11](documentation/11-plugin.md)).

The full walk-through is in [documentation/31-coolify-hosting.md](documentation/31-coolify-hosting.md).

## Repository layout

| Folder or file | Content |
|---|---|
| `core/` | The Coolify API client and the log formatting, with no Minecraft dependency |
| `plugin/` | The Paper plugin (`CoolifyBridge.jar`) |
| `server/config/` | Paper and Bukkit config copied into the server at every start |
| `ci/` | The smoke test and the fake Coolify API |
| `Dockerfile`, `docker-compose.yml` | The server image and the way to run it |
| `documentation/` | The documentation |

## ⚠️ Not covered by the repository

The Minecraft world and the plugin's `config.yml` and `bindings.yml` live in the `minecraft-data` volume and are not rewritten at every start. Everything else is: see [documentation/10-server.md](documentation/10-server.md#what-is-rewritten-at-every-start). To change the world type, delete the volume (this deletes the world).

## Documentation

Everything else is in the [documentation/](documentation/README.md) folder: the Coolify API and token, the links between the server and Coolify, the server image, the plugin, its commands and configuration, verification, troubleshooting, Docker Compose, Coolify hosting and development.

## Limits

- A written book page holds about 14 lines of about 19 characters, so long log lines take several lines.
- "Deploying" (yellow) comes from Coolify's running deployments, matched by application name.
- A lever cannot tell "stopped on purpose" from "crashed": both read as stopped (OFF).

More in [documentation/11-plugin.md](documentation/11-plugin.md#limits).

## License

See `LICENSE`.
