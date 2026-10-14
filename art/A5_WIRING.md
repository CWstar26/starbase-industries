# A5 – Horizontal test stand: wiring notes for NeoForge Coder

Art only; no Java, blockstate or registration exists yet.

## Register
- Block `spacexworks:horizontal_test_stand` with a horizontal `FACING` property (north/east/south/west).
  `facing=north` means the **nozzle points north (-Z)**. Recipe: reuse the vertical stand controller recipe (per Chaz/PM).
- Blockstate (to add): `facing=north` → model `spacexworks:block/horizontal_test_stand`, east `y:90`, south `y:180`, west `y:270`.
- Item model `models/item/horizontal_test_stand.json` → `{"parent":"spacexworks:block/horizontal_test_stand"}`.
- Use a non-full-cube shape (`noOcclusion()`): elements spill 0.5 block east/west (x -8..24 px) and 1 block north/south (z -16..32 px).
  Collision/selection: suggest the block's own 1×1 cube, or a VoxelShape covering x -8..24, y 0..22, z -16..32 (in px/16).

## Files
- `models/block/horizontal_test_stand.json` – base plate, 2 saddles, horizontal Merlin (chamber, throat, nozzle, injector dome, turbopump), thrust-take-out frame + load cell at the south end, flame deflector at the north end.
- Textures `textures/block/hts_frame.png`, `hts_engine.png`, `hts_turbopump.png`, `hts_deflector.png` (64 px).
- `textures/block/test_fire_plume.png` + `.mcmeta` – 64×512 vertical strip, 8 frames of 64×64, frametime 2, interpolate. Plume is drawn pointing **down the texture** (nozzle at top edge, v=0).

## Rendering the plume (BlockEntityRenderer, only while a test fire is running)
1. Use `RenderType.entityTranslucentEmissive(spacexworks:textures/block/test_fire_plume.png)` (or `eyes`) with full-bright light (`LightTexture.FULL_BRIGHT`).
   Because it's a block-atlas sprite with .mcmeta, either sample it via the block atlas sprite (`TextureAtlasSprite` from `InventoryMenu.BLOCK_ATLAS`) so animation is automatic, or bind the PNG directly and pick frame `(gameTime / 2) % 8` yourself (v0 = frame/8, v1 = (frame+1)/8).
2. Rotate by the block's FACING, then draw two crossed quads (vertical and horizontal planes) along -Z starting at the nozzle exit: block-local z = -0.5 (-8 px), centre x = 0.5, y = 0.625 (10 px).
   Length ~2.5 blocks (ends at the deflector face at z=-13/16 and fans out; it's fine to render through/over the deflector), width ~0.9 block at the nozzle growing to ~1.5.
3. Scale alpha/length with throttle (0.6–1.0) and add a slight per-tick jitter (±5 % length). Optional: spawn `CAMPFIRE_COSY_SMOKE` at the deflector.
