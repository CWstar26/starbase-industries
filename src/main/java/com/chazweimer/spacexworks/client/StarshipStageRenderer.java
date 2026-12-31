package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.starship.StarshipSpec;
import com.chazweimer.spacexworks.starship.StarshipStageBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Draws a standing Super Heavy or ship from its single block. Rendering only. */
public final class StarshipStageRenderer implements BlockEntityRenderer<StarshipStageBlockEntity> {
    public StarshipStageRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(StarshipStageBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() != null) {
            light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above());
        }
        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        if (be.ship()) StarshipRenderer.ship(pose, buffer, light);
        else StarshipRenderer.booster(pose, buffer, light);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(StarshipStageBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 256; }

    @Override
    public AABB getRenderBoundingBox(StarshipStageBlockEntity be) {
        var p = be.getBlockPos();
        double r = StarshipSpec.WIDTH;
        int h = be.ship() ? StarshipSpec.SHIP_HEIGHT : StarshipSpec.BOOSTER_HEIGHT;
        return new AABB(p.getX() - r, p.getY(), p.getZ() - r, p.getX() + 1 + r, p.getY() + h + 1, p.getZ() + 1 + r);
    }
}
