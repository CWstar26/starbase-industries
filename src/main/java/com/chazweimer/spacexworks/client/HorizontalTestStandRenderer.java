package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.stand.HorizontalTestStandBlock;
import com.chazweimer.spacexworks.stand.HorizontalTestStandBlockEntity;
import com.chazweimer.spacexworks.stand.PlumeShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.resources.model.BakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;

/** A5: draws the 8-frame test_fire_plume out of the nozzle side, only while a test fire is running. */
public final class HorizontalTestStandRenderer implements BlockEntityRenderer<HorizontalTestStandBlockEntity> {
    public static final net.minecraft.client.resources.model.ModelResourceLocation ENGINE =
            net.minecraft.client.resources.model.ModelResourceLocation.standalone(
                    ResourceLocation.fromNamespaceAndPath(SpaceXWorks.MOD_ID, "block/horizontal_test_stand_engine"));
    public static final ResourceLocation SPLASH = ResourceLocation.fromNamespaceAndPath(SpaceXWorks.MOD_ID, "block/test_fire_splash");
    public static final ResourceLocation PLUME = ResourceLocation.fromNamespaceAndPath(SpaceXWorks.MOD_ID, "block/test_fire_plume");

    public HorizontalTestStandRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(HorizontalTestStandBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        Direction facing = be.getBlockState().hasProperty(HorizontalTestStandBlock.FACING)
                ? be.getBlockState().getValue(HorizontalTestStandBlock.FACING) : Direction.NORTH;
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(PlumeShape.yRotation(facing.toYRot())));
        pose.translate(-0.5, 0.0, -0.5);
        if (be.engineShown()) {
            // Graphics Lead's split Merlin (same coordinates as the stand model, authored nozzle-north).
            BakedModel engine = Minecraft.getInstance().getModelManager().getModel(ENGINE);
            if (engine != Minecraft.getInstance().getModelManager().getMissingModel()) {
                Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffer.getBuffer(RenderType.cutout()),
                        null, engine, 1.0F, 1.0F, 1.0F, light, overlay, ModelData.EMPTY, RenderType.cutout());
            }
        }
        if (be.firing()) {
            plume(be, partialTick, pose, buffer);
            splash(be, pose, buffer);
        }
        pose.popPose();
    }

    private static void plume(HorizontalTestStandBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffer) {
        int throttle = be.firingThrottle();
        double time = be.getLevel().getGameTime() + partialTick;
        // Starts at the nozzle exit (z -8 px) and ends at the deflector face (z -13 px), fanning to the cone's width there.
        float len = (float) PlumeShape.clippedLength(throttle, time);
        float w0 = (float) PlumeShape.halfWidthAtNozzle(throttle);
        float w1 = (float) PlumeShape.halfWidthAtClip(throttle, time);
        float vFrac = (float) PlumeShape.clipFraction(throttle, time);
        int alpha = (int) Math.round(255 * PlumeShape.scale(throttle));
        // Animated block-atlas sprite: the 8 frames advance on their own (mcmeta frametime 2, interpolated).
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(PLUME);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS));
        pose.pushPose();
        pose.translate(PlumeShape.NOZZLE_X, PlumeShape.NOZZLE_Y, PlumeShape.NOZZLE_Z);
        PoseStack.Pose p = pose.last();
        float z1 = -len;
        // Vertical plane (x = 0) and horizontal plane (y = 0); texture v runs from the nozzle (v0) down the plume.
        quad(vc, p, sprite, vFrac, alpha, 0, w0, 0, 0, -w0, 0, 0, -w1, z1, 0, w1, z1, 1, 0, 0);
        quad(vc, p, sprite, vFrac, alpha, -w0, 0, 0, w0, 0, 0, w1, 0, z1, -w1, 0, z1, 0, 1, 0);
        pose.popPose();
    }

    /** Deflector splash: one quad facing the engine, bottom-centred, scaled by throttle (both windings: no culling). */
    private static void splash(HorizontalTestStandBlockEntity be, PoseStack pose, MultiBufferSource buffer) {
        int throttle = be.firingThrottle();
        float size = (float) PlumeShape.splashSize(throttle);
        int alpha = (int) Math.round(255 * PlumeShape.scale(throttle));
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(SPLASH);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose p = pose.last();
        float x0 = (float) (PlumeShape.SPLASH_CENTRE_X - size / 2), x1 = (float) (PlumeShape.SPLASH_CENTRE_X + size / 2);
        float y0 = (float) PlumeShape.SPLASH_BOTTOM_Y, y1 = y0 + size;
        float z = (float) PlumeShape.SPLASH_Z;
        float u0 = sprite.getU0(), u1 = sprite.getU1(), vTop = sprite.getV0(), vBottom = sprite.getV1();
        // Front (normal +Z, toward the engine) and back windings.
        v(vc, p, x0, y0, z, u0, vBottom, alpha, 0, 0, 1);
        v(vc, p, x1, y0, z, u1, vBottom, alpha, 0, 0, 1);
        v(vc, p, x1, y1, z, u1, vTop, alpha, 0, 0, 1);
        v(vc, p, x0, y1, z, u0, vTop, alpha, 0, 0, 1);
        v(vc, p, x0, y1, z, u0, vTop, alpha, 0, 0, -1);
        v(vc, p, x1, y1, z, u1, vTop, alpha, 0, 0, -1);
        v(vc, p, x1, y0, z, u1, vBottom, alpha, 0, 0, -1);
        v(vc, p, x0, y0, z, u0, vBottom, alpha, 0, 0, -1);
    }

    /** Corners: nozzle-left, nozzle-right, end-right, end-left. Both windings, so it shows from either side. */
    private static void quad(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite s, float vFrac, int a,
            float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
            float nx, float ny, float nz) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV0() + (s.getV1() - s.getV0()) * vFrac;
        v(vc, p, ax, ay, az, u0, v0, a, nx, ny, nz);
        v(vc, p, bx, by, bz, u1, v0, a, nx, ny, nz);
        v(vc, p, cx, cy, cz, u1, v1, a, nx, ny, nz);
        v(vc, p, dx, dy, dz, u0, v1, a, nx, ny, nz);
        v(vc, p, dx, dy, dz, u0, v1, a, -nx, -ny, -nz);
        v(vc, p, cx, cy, cz, u1, v1, a, -nx, -ny, -nz);
        v(vc, p, bx, by, bz, u1, v0, a, -nx, -ny, -nz);
        v(vc, p, ax, ay, az, u0, v0, a, -nx, -ny, -nz);
    }

    private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float vv, int a, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(255, 255, 255, a).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(p, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(HorizontalTestStandBlockEntity be) {
        BlockPos p = be.getBlockPos();
        double r = 1.0; // the model overhangs up to 1 block; plume and splash (0.75 half width) stay inside that
        return new AABB(p.getX() - r, p.getY(), p.getZ() - r, p.getX() + 1 + r, p.getY() + 2, p.getZ() + 1 + r);
    }
}
