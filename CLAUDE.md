# CLAUDE.md

- Documentation must always be kept up to date. Any change to `docker-compose.yml`, the `Dockerfile`, the server config, the plugin's commands, permissions, `config.yml` or Coolify API calls must update `README.md` in the same change.
- Claude's knowledge from memory is not reliable and must be verified before it is stated as fact or written into the code or README. Check it against a real source: the Coolify API source and OpenAPI spec, the Paper API source, the itzg/minecraft-server docs, the local tools, or the repo itself. When something cannot be verified, say so explicitly instead of presenting it as certain.
- Never write the Coolify token into a file, a log line or a chat message. It is read only from the `COOLIFY_TOKEN` environment variable.
