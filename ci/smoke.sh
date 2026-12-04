#!/usr/bin/env bash
# Boots a real Paper server with the plugin and a fake Coolify API, runs a few console commands,
# and checks the logs. Usage: ci/smoke.sh <minecraft-version>
set -euo pipefail
VERSION="${1:-26.3}"
UA="coolify-minecraft-ci (https://github.com/nlhomme/coolify-minecraft)"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/run"
rm -rf "$RUN" && mkdir -p "$RUN/plugins"

URL=$(curl -fsSL -H "User-Agent: $UA" "https://fill.papermc.io/v3/projects/paper/versions/$VERSION/builds" \
  | jq -r 'first(.[] | select(.channel == "STABLE") | .downloads."server:default".url)')
[ -n "$URL" ] && [ "$URL" != "null" ] || { echo "No stable Paper build for $VERSION"; exit 1; }
echo "Paper: $URL"
curl -fsSL -H "User-Agent: $UA" -o "$RUN/paper.jar" "$URL"
cp "$ROOT/plugin/build/libs/CoolifyBridge.jar" "$RUN/plugins/"
# The same as COPY_CONFIG_DEST=/data in the image: server/config/ goes into the server directory.
cp -r "$ROOT/server/config/." "$RUN/"
echo "eula=true" > "$RUN/eula.txt"
# The same world settings as docker-compose.yml.
cat > "$RUN/server.properties" <<'PROPS'
level-type=minecraft\:flat
generator-settings={"layers"\:[{"block"\:"minecraft\:bedrock","height"\:1},{"block"\:"minecraft\:smooth_stone","height"\:1}],"biome"\:"minecraft\:the_void"}
generate-structures=false
difficulty=peaceful
view-distance=4
simulation-distance=4
online-mode=false
server-port=25599
PROPS

python3 "$ROOT/ci/mock_coolify.py" 8081 > "$RUN/mock.log" 2>&1 &
MOCK=$!
trap 'kill $MOCK 2>/dev/null || true' EXIT

# Commands are sent once the server is up: list, logs, deploy, start.
(
  for _ in $(seq 1 180); do grep -q 'Done (' "$RUN/server.log" 2>/dev/null && break; sleep 1; done
  sleep 15
  echo "coolify list"; sleep 2
  echo "coolify logs pg"; sleep 2
  echo "coolify deploy web-app"; sleep 2
  echo "coolify start plausible"; sleep 15
  echo "stop"
) | (cd "$RUN" && COOLIFY_TOKEN=ci-token COOLIFY_URL=http://127.0.0.1:8081 \
      timeout 300 java -Xms512M -Xmx1G -jar paper.jar --nogui) > "$RUN/server.log" 2>&1 || true

echo "----- server log: plugin lines -----"
grep -n -A30 -E 'CoolifyBridge|Coolify\]' "$RUN/server.log" | grep -vE '^[0-9]+-\s+at (net\.minecraft|io\.papermc\.paper\.threadedregions|com\.mojang)' | head -n 200
echo "----- server log: worlds -----"
grep -E "Preparing level|Preparing start region|minecraft:the_(nether|end)|Done \(" "$RUN/server.log" || true
echo "----- mock log -----"; cat "$RUN/mock.log"

fail=0
check() { if grep -qE "$2" "$3"; then echo "PASS: $1"; else echo "FAIL: $1"; fail=1; fi; }
check "plugin enabled"            'Enabling CoolifyBridge'                      "$RUN/server.log"
check "connected to the mock"     'Connected to Coolify 4.0.0-mock'             "$RUN/server.log"
check "list shows resources"      '3 resources'                                 "$RUN/server.log"
check "runtime logs in console"   'db ready to accept connections'              "$RUN/server.log"
check "deploy queued"             'deployment queued'                           "$RUN/server.log"
check "service start"             'Service starting request queued'             "$RUN/server.log"
check "token sent"                'MOCK GET /api/v1/resources auth=ok'          "$RUN/mock.log"
if grep -qE 'Error occurred while enabling|Could not load .*CoolifyBridge' "$RUN/server.log"; then
  echo "FAIL: plugin error in the log"; fail=1
fi
if grep -qE "minecraft:the_(nether|end)" "$RUN/server.log"; then
  echo "FAIL: the Nether or the End was loaded"; fail=1
fi
exit $fail
