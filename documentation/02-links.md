# 02 - Links between the server and Coolify

## The container must reach Coolify

The plugin calls Coolify's API from inside the server container, on Coolify's internal address. In the resource's **Advanced** section, under **Docker compose**, set **Predefined network** to **Connect to predefined network**, then redeploy. Without it, the server cannot resolve `coolify:8080` and the plugin logs `Coolify did not answer`.

The names of the screens may vary between Coolify versions.

## Variables that must match

| Variable | Must match |
|---|---|
| `COOLIFY_URL` | Coolify's address on the network the container is on. Default `http://coolify:8080` (no `/api/v1` suffix). It overrides `coolify.url` in `config.yml` ([13](13-configuration.md)). |
| `COOLIFY_TOKEN` | A token of this Coolify, with the abilities in [01](01-coolify-api.md). |
| Allowed IPs (in Coolify) | If restricted, must include the Docker subnet of the container ([01](01-coolify-api.md)). |

## Ports

| Port | Usage |
|---|---|
| `25565/tcp` | Minecraft, published on the host. Players connect to `<host-ip>:25565`. |

Minecraft is not HTTP, so it does not go through Coolify's proxy: open `25565/tcp` in the host firewall and connect to `<host-ip>:25565`, or to a DNS name pointing at the host. RCON is off, so no other port is needed.
