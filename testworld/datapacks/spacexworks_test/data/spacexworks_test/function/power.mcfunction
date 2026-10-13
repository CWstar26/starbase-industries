# TEST SHORTCUT (needs Mekanism): creative energy cube on the outside of the Giga Bay energy port (22,-58,0).
# A setblock-placed cube is empty with all sides off, so give it energy and set every side to energy output + eject.
# Verified headlessly: Mekanism keeps the bay buffer at 500000/500000 RF while a craft runs.
setblock 22 -58 -1 mekanism:creative_energy_cube[facing=south]
data merge block 22 -58 -1 {energy_containers:[{container:0b,stored:1000000000L}],component_config:{eject0:1b,config0:[I;4,4,4,4,4,4]}}
