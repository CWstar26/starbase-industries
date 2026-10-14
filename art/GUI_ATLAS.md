# GUI atlas – `spacexworks:textures/gui/widgets.png` (256×256)

All coordinates in pixels (u, v, width, height); blit with texture size 256×256.

| sprite | u | v | w | h | notes |
|---|---|---|---|---|---|
| `fluid_bar_empty` | 0 | 0 | 18 | 72 | frame+dark interior; inner fill area x+1..x+16, y+1..y+70 |
| `fluid_bar_full` | 18 | 0 | 18 | 72 | frame + white interior with ticks (tint) |
| `fluid_fill_overlay` | 36 | 0 | 16 | 70 | white, tint with fluid colour, blit bottom-up |
| `fluid_gauge_ticks` | 52 | 0 | 6 | 70 | draw over the fill |
| `power_bar_empty` | 60 | 0 | 12 | 72 | inner x+1..x+10, y+1..y+70 |
| `power_bar_fill` | 73 | 1 | 10 | 70 | green(top)->red(bottom); blit bottom-up so low charge shows red |
| `progress_arrow_empty` | 0 | 80 | 24 | 17 |  |
| `progress_arrow_full_white` | 24 | 80 | 24 | 17 | tintable |
| `progress_arrow_full` | 48 | 80 | 24 | 17 | blue; blit width = progress*24 |
| `burn_empty` | 76 | 81 | 14 | 14 |  |
| `burn_full` | 90 | 81 | 14 | 14 | blit from bottom: v offset = 14-h |
| `button_normal` | 0 | 100 | 20 | 20 | 9-slice 3px border |
| `button_hover` | 20 | 100 | 20 | 20 | 9-slice 3px border |
| `button_pressed` | 40 | 100 | 20 | 20 | 9-slice 3px border |
| `button_disabled` | 60 | 100 | 20 | 20 | 9-slice 3px border |
| `sideconfig_panel` | 0 | 128 | 104 | 96 | title strip y+3..y+4; face grid origin at panel(26,22), see layout |
| `sideconfig_close` | 92 | 134 | 9 | 9 |  |
| `face_input` | 112 | 128 | 16 | 16 |  |
| `face_output` | 130 | 128 | 16 | 16 |  |
| `face_off` | 148 | 128 | 16 | 16 |  |
| `face_hover_ring` | 166 | 128 | 16 | 16 |  |
| `sideconfig_tab` | 112 | 150 | 22 | 22 | attach to the GUI's right edge, overlapping by 2px |
| `sideconfig_tab_active` | 136 | 150 | 22 | 22 | attach to the GUI's right edge, overlapping by 2px |

## Side-config sub-window layout
Panel `sideconfig_panel` (104×96). Face buttons are 16×16 on an 18 px grid, origin at panel-relative (26, 22). Unfolded cube:

| face | col | row | panel-relative x,y |
|---|---|---|---|
| top | 1 | 0 | (44, 22) |
| left | 0 | 1 | (26, 40) |
| front | 1 | 1 | (44, 40) |
| right | 2 | 1 | (62, 40) |
| back | 3 | 1 | (80, 40) |
| bottom | 1 | 2 | (44, 58) |

(panel-relative = (26 + col*18, 22 + row*18). The reference cross is pre-drawn on the panel background so only the state sprite needs blitting on top.)
States: `face_input` (LOX blue) / `face_output` (RP-1 orange) / `face_off` (grey); draw `face_hover_ring` on hover. Draw the face letter (F/B/L/R/U/D) with the font, white with shadow, centred.
Close button `sideconfig_close` at panel-relative (92, 6). Tab icon `sideconfig_tab` / `_active`, 22×22, on the machine GUI's right edge.

## Machine backgrounds (restyled in place, dimensions & every coordinate unchanged)
- `giga_bay.png` 176×184 (sprites at u≥176 untouched: arrow 176,0 23×16; bar 176,16 12×70).
- `test_stand_controller.png` 176×166 (sprites at u≥176 untouched: presets/start 176,…; knob 176,40 6×10).
- `launch_console.png` 176×166.
- Only the flat panel grey/bevel/slot greys were recoloured; slots, readouts and sprite regions keep their exact pixel positions. Blue header strip at y 3–4, orange footer line at y = h−6.
- Not textured (drawn with `graphics.fill`): `LaunchConsoleScreen` (176×222), `FalconVehicleScreen` (176×222); `TestStandScreen` uses vanilla `furnace.png`. To restyle these, switch them to a texture – suggested panel colour 0xFFC4C8CE, slot 0xFF4E525A.
- Giga Bay fluid bar is 12×70 in code; `fluid_bar_*` here are 18×72 (16×70 inner). Use `power_bar_*` (12×72 / 10×70 inner) proportions if the 12 px width must stay.
