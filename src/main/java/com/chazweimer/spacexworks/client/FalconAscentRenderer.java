package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.falcon.FalconAscentEntity;
import com.chazweimer.spacexworks.registry.ModFalcon;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class FalconAscentRenderer extends EntityRenderer<FalconAscentEntity> {
    public FalconAscentRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FalconAscentEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.translate(-0.5D, 0.0D, -0.5D);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                ModFalcon.VEHICLE_BLOCK.get().defaultBlockState(), pose, buffer, light, OverlayTexture.NO_OVERLAY);
        if (entity.hasGridFins()) {
            GridFinRenderer.render(pose, buffer, light, entity.gridFins(), entity.finAngle());
        }
        if (entity.hasLegs()) {
            LandingLegRenderer.render(pose, buffer, light, entity.legAngle(partialTick));
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FalconAscentEntity entity) {
        return com.chazweimer.spacexworks.SpaceXWorks.id("textures/block/falcon_vehicle.png");
    }
}
