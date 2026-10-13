# SpaceX Parody test scene. Flat world: ground surface is y=-61, stand on y=-60.
gamerule doDaylightCycle false
gamerule doWeatherCycle false
gamerule doMobSpawning false
gamerule doInsomnia false
gamerule doPatrolSpawning false
gamerule doTraderSpawning false
time set 6000
weather clear
difficulty peaceful
setworldspawn 6 -60 -8
forceload add -8 -16 40 24
kill @e[type=!player]
# Clear the scene area (in case of re-run)
fill -4 -60 -6 16 -50 6 air
# Launch consoles facing each direction, 4 blocks apart, along x
setblock 0 -60 0 spacexworks:launch_console[facing=north]
setblock 4 -60 0 spacexworks:launch_console[facing=east]
setblock 8 -60 0 spacexworks:launch_console[facing=south]
setblock 12 -60 0 spacexworks:launch_console[facing=west]
# Sea-level Merlin engine beside the north-facing console (no engine stats; display only)
setblock 1 -60 0 spacexworks:merlin_engine{type:"sea-level"}
# Giga Bay 9x9x18: x 20..28, y -60..-43, z 0..8
fill 20 -60 0 28 -43 8 spacexworks:giga_bay_casing
fill 21 -59 1 27 -44 7 air
fill 20 -60 0 28 -60 0 spacexworks:giga_bay_frame
fill 20 -60 8 28 -60 8 spacexworks:giga_bay_frame
fill 20 -60 0 20 -60 8 spacexworks:giga_bay_frame
fill 28 -60 0 28 -60 8 spacexworks:giga_bay_frame
fill 20 -43 0 28 -43 0 spacexworks:giga_bay_frame
fill 20 -43 8 28 -43 8 spacexworks:giga_bay_frame
fill 20 -43 0 20 -43 8 spacexworks:giga_bay_frame
fill 28 -43 0 28 -43 8 spacexworks:giga_bay_frame
fill 20 -60 0 20 -43 0 spacexworks:giga_bay_frame
fill 28 -60 0 28 -43 0 spacexworks:giga_bay_frame
fill 20 -60 8 20 -43 8 spacexworks:giga_bay_frame
fill 28 -60 8 28 -43 8 spacexworks:giga_bay_frame
# Glass windows on the north (z=0) and east (x=28) walls
fill 21 -54 0 27 -47 0 spacexworks:giga_bay_glass
fill 28 -54 1 28 -47 7 spacexworks:giga_bay_glass
# Controller, energy port and item port on the north wall
setblock 24 -58 0 spacexworks:giga_bay_controller
setblock 22 -58 0 spacexworks:giga_bay_energy_port
setblock 26 -58 0 spacexworks:giga_bay_item_port
# TEST SHORTCUT: Mekanism creative cube powers the energy port. The bay starts empty (approved);
# to load one recipe of inputs, run /function spacexworks_test:stock or /spacexworks_test stockbay 24 -58 0.
function spacexworks_test:power
