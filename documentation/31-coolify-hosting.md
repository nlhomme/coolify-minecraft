# 31 - Host on Coolify

The steps, in order. The names of the screens may vary between Coolify versions.

## 1. Enable API access and create the token

See [01 - The Coolify API](01-coolify-api.md).

## 2. Create the resource

Create a new resource from this repository with the **Docker Compose** build pack. Coolify builds the image from the `Dockerfile` ([10](10-server.md)).

## 3. Set the environment variables

In the resource's environment variables ([10](10-server.md#variables) lists them all):

- `COOLIFY_TOKEN`: the token. Mark it as **secret** and lock it.
- `EULA`: `true`.
- `OPS` and `WHITELIST`: your Minecraft username, so you can join and are an operator.

They must be available **at runtime**: a variable ticked only as a build variable does not reach the container.

## 4. Connect to the Coolify network

See [02 - Links](02-links.md#the-container-must-reach-coolify): **Predefined network**, then redeploy.

## 5. Open the port

Open `25565/tcp` in the host firewall and connect to `<host-ip>:25565` ([02](02-links.md#ports)). No domain or proxy setting is needed.

## 6. Join

Join the server: the control room builds itself ([11](11-plugin.md#the-control-room-builds-itself)).

## Later

- Coolify rebuilds only on a push to the repository or a click on Redeploy. Changing a variable needs a redeploy; the volume keeps the world and the bindings ([10](10-server.md#what-is-rewritten-at-every-start)).
- The compose file's healthcheck is used as is: there is nothing to set in the resource.
