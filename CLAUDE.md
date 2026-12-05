# CLAUDE.md

A Paper plugin (CoolifyBridge) and the Docker image that runs it, to see and control Coolify resources from Minecraft. The repository holds the plugin, its API client, the server config and the documentation.

## Rule: the documentation must ALWAYS be up to date

Any change to the repo that alters what a reader would do or expect must update the documentation **in the same change**, never later. That covers `README.md`, every article in `documentation/`, and the comments in `Dockerfile`, `docker-compose.yml`, `config.yml` and `plugin.yml`. In particular: `docker-compose.yml`, the `Dockerfile`, `server/config/`, the plugin's commands, permissions, `config.yml` and the Coolify API calls.

- Before finishing a change, ask: does any sentence, table, command or example in the documentation now say something false or incomplete? If yes, fix it now.
- A new file, variable, port, command, permission, config key or log message is not done until it is documented.
- When something is removed or renamed, remove or rename every mention of it; search the whole repo for the old name.
- Commands and examples in the documentation must be ones that work as written. If one could not be tried, say so in the text.
- If the documentation and the code disagree, that is a bug: fix it even if it is unrelated to the task at hand, or report it.

### Where each change is documented

| Change | Update |
|---|---|
| Coolify API call, token ability | `documentation/01-coolify-api.md` |
| Network, port, `COOLIFY_URL` | `documentation/02-links.md` |
| `Dockerfile`, variable, tuning, `server/config/` | `documentation/10-server.md`, and `30-docker-compose.md` |
| Blocks, panels, binding, limits | `documentation/11-plugin.md` |
| Command or permission | `documentation/12-commands.md` |
| `config.yml` key | `documentation/13-configuration.md` |
| Test, CI | `documentation/20-verify.md`, `40-development.md` |
| Log or chat message | `documentation/21-troubleshooting.md` |
| Coolify setup steps | `documentation/31-coolify-hosting.md` |

### Before every commit or push

The owner also edits files by hand, so the changes about to be committed are not only yours. When asked to commit or push, apply this rule to **everything** that is going in, whoever made it:

1. Look at the full set of changes first (`git status`, `git diff`, staged and unstaged, plus untracked files), not only at what you changed in this session.
2. For each change you did not make yourself, check it against the documentation and `docker-compose.yml` exactly as you would for your own: is anything now false, missing or renamed?
3. If something needs updating, update it and include it in the same commit. Tell the owner what you added and why, so they can object.
4. If a manual change looks unintended or contradicts the documentation and you cannot tell which side is right, do not guess: ask before committing.
5. Run `./gradlew build` before committing when the changes touch the plugin or the API client, and `ci/smoke.sh 26.3` when they touch the plugin's behaviour, `server/config/` or the compose file.

Never commit a state where the documentation is known to be out of date.

## Rule: facts must be verified

Claude's knowledge from memory is not reliable and must be verified before it is stated as fact or written into the code or the documentation. Check it against a real source: the Coolify API source and OpenAPI spec, the Paper API source, the itzg/minecraft-server docs, the local tools, or the repo itself. When something cannot be verified, say so explicitly instead of presenting it as certain. Do not copy a log or error message into the documentation without finding it in the source.

## Rule: the way of running the server stays equivalent everywhere

`docker-compose.yml` is the supported way to run the image: the `Dockerfile` sets no variable. So:

- An environment variable is added, renamed or removed (in the compose file, or read by the plugin): change it in `docker-compose.yml`, in `documentation/10-server.md` and `30-docker-compose.md` in the same change.
- A default value, a required/optional status or a port changes: change it in the compose file and in the documentation.
- A world setting is added to the compose file: add it to the `server.properties` written by `ci/smoke.sh`, as its comment says.
- A change in `server/config/` is documented in `documentation/10-server.md` (Tuning, rewrite table).

## Rule: the token stays secret

Never write the Coolify token into a file, a log line or a chat message. It is read only from the `COOLIFY_TOKEN` environment variable.

## Check

`./gradlew build` (unit tests, plugin jar) and `ci/smoke.sh 26.3` (real Paper server, fake Coolify). See `documentation/20-verify.md` for what they do not cover: the compose file, the blocks in the world and a real Coolify.

## Conventions

- The documentation is in English, in `documentation/`, as numbered articles: `01`-`02` before you start, `10`-`13` the pieces, `20`-`21` once installed, `30`-`31` run and host, `40` contributors. `documentation/README.md` is the index; add every new article to it.
- `README.md` stays short: what it is, a quick start, the layout, and a link to `documentation/`. Details go in the articles, not in the README.
- Articles on the pieces (`10`-`13`) describe the piece itself. Anything specific to a host (Coolify) goes in `31-`.
- Never commit secrets: values come from environment variables.
