#!/usr/bin/env bash
# Builds run/saves/spacexworks_test headlessly: dedicated server generates a flat creative world,
# runs spacexworks_test:setup, stops, then the world is copied into the client saves folder.
set -euo pipefail
cd "$(dirname "$0")/.."
RUN=run
WORLD=sx_test_gen
mkdir -p "$RUN"
echo "eula=true" > "$RUN/eula.txt"
cat > "$RUN/server.properties" <<PROPS
level-name=$WORLD
level-type=minecraft\:flat
generator-settings={"layers"\:[{"block"\:"minecraft\:bedrock","height"\:1},{"block"\:"minecraft\:dirt","height"\:2},{"block"\:"minecraft\:grass_block","height"\:1}],"biome"\:"minecraft\:plains"}
gamemode=creative
force-gamemode=true
difficulty=peaceful
spawn-monsters=false
spawn-animals=false
spawn-npcs=false
generate-structures=false
online-mode=false
allow-flight=true
enable-command-block=true
enable-rcon=true
rcon.port=25575
rcon.password=sxtest
server-ip=127.0.0.1
PROPS
rm -rf "$RUN/$WORLD" "$RUN/logs/latest.log"
mkdir -p "$RUN/$WORLD/datapacks"
cp -r testworld/datapacks/spacexworks_test "$RUN/$WORLD/datapacks/"
./gradlew runServer --console=plain > "$RUN/sx_server.out" 2>&1 &
GRADLE_PID=$!
until grep -q 'RCON running' "$RUN/logs/latest.log" 2>/dev/null; do
  kill -0 $GRADLE_PID 2>/dev/null || { echo "server exited early"; tail -40 "$RUN/sx_server.out"; exit 1; }
  sleep 2
done
python3 tools/rcon.py 25575 sxtest "function spacexworks_test:setup" "execute if block 24 -58 0 spacexworks:giga_bay_controller" "forceload query 24 0" "execute if block 0 -61 0 minecraft:grass_block" "execute if block 1 -60 0 spacexworks:merlin_engine" "save-all flush" || true
sleep 5
python3 tools/rcon.py 25575 sxtest "execute if block 24 -58 0 spacexworks:giga_bay_controller[formed=true]" \
  "execute if block 22 -58 -1 mekanism:creative_energy_cube" "spacexworks_test recipes" "data get block 22 -58 -1" "data get block 24 -58 0 Items" "data get block 24 -58 0 Energy" "data get block 24 -58 0 Progress" || true
sleep 30
python3 tools/rcon.py 25575 sxtest "data get block 24 -58 0 Energy" "data get block 24 -58 0 Progress" "save-all flush" "stop" || true
wait $GRADLE_PID || true
# Do not leave RCON enabled for later runServer use.
sed -i 's/^enable-rcon=true/enable-rcon=false/' "$RUN/server.properties"
python3 tools/singleplayer_level.py "$RUN/$WORLD/level.dat"
rm -rf "$RUN/saves/spacexworks_test"
mkdir -p "$RUN/saves"
cp -r "$RUN/$WORLD" "$RUN/saves/spacexworks_test"
rm -f "$RUN/saves/spacexworks_test/session.lock"
echo "Built $RUN/saves/spacexworks_test"
