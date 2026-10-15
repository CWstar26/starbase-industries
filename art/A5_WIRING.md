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

## Engine split (vis-3)
The block model `block/horizontal_test_stand` now holds only the stand (base plate, saddles, thrust frame + load cell, deflector + braces).
The Merlin (chamber, throat, nozzle_mid, nozzle_exit, turbopump, injector_dome) is in `block/horizontal_test_stand_engine`, with **identical coordinates**
(same block-space origin, authored facing north = nozzle toward -Z). Textures: `hts_engine` (dark nozzle metal, copper chamber band) and `hts_turbopump`.

1. Register it as an additional model:
```java
public static final ModelResourceLocation ENGINE = ModelResourceLocation.standalone(SpaceXWorks.id("block/horizontal_test_stand_engine"));
// ModelEvent.RegisterAdditional
event.register(HorizontalTestStandRenderer.ENGINE);
```
2. In `HorizontalTestStandRenderer.render`, when the engine slot is non-empty:
```java
pose.pushPose();
pose.translate(0.5, 0, 0.5);
pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180)); // north=0, east=-90 (blockstate y:90), south=180, west=90
pose.translate(-0.5, 0, -0.5);
BakedModel m = Minecraft.getInstance().getModelManager().getModel(ENGINE);
Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), null, m, 1f, 1f, 1f, light, overlay, ModelData.EMPTY, RenderType.cutout());
pose.popPose();
```
   The rotation must match the blockstate (`facing=east` → `y:90` etc.); blockstate y rotations are clockwise seen from above, i.e. `Axis.YP.rotationDegrees(-y)`.
3. The plume still starts at the nozzle exit (z = -8 px) and should be clipped/ended at the deflector face (z = -13 px … -16 px); in vis-3 (34b) it renders through the deflector.

## Engine rework + deflector splash (vis-4)
`block/horizontal_test_stand_engine` now has a stepped bell: 4 nozzle steps widening toward the exit (exit still at **z = -8 px**, 14×14 px, centred x 8 / y 10),
then a copper throat ring, convergent section, dark chamber, injector dome, turbopump and turbine exhaust. `hts_engine.png` layout: v 0–3 copper (throat only),
v 3–14 dark metal with regen tubes, v 14–16 sooty interior (exit face). Footprint and plume start point are unchanged.

### Splash: `textures/block/test_fire_splash.png` (+ .mcmeta)
64×512 vertical strip, 8 frames of 64×64, frametime 2, interpolate. Bright core at bottom-centre, flame fanning sideways and upward, alpha-faded edges.

Render in `HorizontalTestStandRenderer`, **only while firing**:
- Same render setup as the plume: translucent emissive (`RenderType.entityTranslucentEmissive` or the block-atlas sprite with a translucent type), `LightTexture.FULL_BRIGHT`, no culling.
- Inside the same FACING rotation about the block centre, draw a quad in the plane of the deflector face, **z = -13/16** (block-local), i.e. facing the engine.
- Centred on the plume axis horizontally (x = 0.5); bottom edge at the base plate top (y = 2/16) so the core sits low and the sheet fans up — the plume axis (y = 10/16) falls in the lower-middle of the sprite.
- Size about **1.5 × 1.5 blocks** (x 0.5 ± 0.75, y 2/16 … 2/16 + 1.5) × throttle (0.6–1.0); optionally a second quad crossed at 90° (vertical plane along Z, half depth) for volume.
- Offset 0.01 toward the engine to avoid z-fighting with the deflector.
