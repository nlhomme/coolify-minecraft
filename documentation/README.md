# Documentation

The articles are numbered in the order you need them to set CoolifyBridge up.

## Before you start

- [01 - The Coolify API](01-coolify-api.md): enable API access, create the token, the abilities it needs, the API calls the plugin makes
- [02 - Links between the server and Coolify](02-links.md): how the container reaches Coolify, and the ports and variables that must match

## The pieces

- [10 - The server image](10-server.md): the Dockerfile, the environment variables, what is rewritten at every start, the tuning
- [11 - The plugin in the world](11-plugin.md): panels, buttons, levers, lamps, signs, lectern, binding your own blocks
- [12 - Commands and permissions](12-commands.md)
- [13 - Configuration](13-configuration.md): `config.yml`

Each article says what the piece does, how to set it up, its variables or keys, and how to check it.

## Once it is installed

- [20 - Verify](20-verify.md): the unit tests and the smoke test, and what they do not cover
- [21 - Troubleshooting](21-troubleshooting.md): the messages in the logs and in chat

## Run and host

- [30 - Run with Docker Compose](30-docker-compose.md): the only supported way to run the server
- [31 - Host on Coolify](31-coolify-hosting.md): the step-by-step setup

## For contributors

- [40 - Development](40-development.md): repository layout, build, CI

## Principles common to everything

- **The token is only read from the `COOLIFY_TOKEN` environment variable.** It is never written to a file, a log line or a chat message.
- **Configuration comes from environment variables and from files in the repository.** Both are applied at every start of the container, so changing one needs a redeploy, not a new world. See [10 - The server image](10-server.md#what-is-rewritten-at-every-start).
- **A missing `COOLIFY_TOKEN` disables the plugin** and logs why. A missing `EULA` stops the container.
- **The Coolify API calls were checked against Coolify's source and OpenAPI spec**, and against a live Coolify instance. An older Coolify may lack some of them ([01](01-coolify-api.md)).
- **The container declares a healthcheck** (`mc-health`, from the image). Coolify uses it to know whether a deployment succeeded.
