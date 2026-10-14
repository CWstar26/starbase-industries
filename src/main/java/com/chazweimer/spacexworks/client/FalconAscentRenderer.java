package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.falcon.FalconAscentEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** In flight: the full-size Falcon 9 (A2) with the e1164c4 fin and leg animation. */
public final class FalconAscentRenderer extends EntityRenderer<FalconAscentEntity> {
    public FalconAscentRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(FalconAscentEntity entity, Frustum frustum, double x, double y, double z) {
        double w = FalconRocketRenderer.layout() == null ? 1.0 : FalconRocketRenderer.layout().scale();
        AABB box = new AABB(entity.getX() - w, entity.getY(), entity.getZ() - w,
                entity.getX() + w, entity.getY() + FalconRocketRenderer.heightBlocks(), entity.getZ() + w);
        return frustum.isVisible(box);
    }

    @Override
    public void render(FalconAscentEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.translate(-0.5D, 0.0D, -0.5D);
        float legs = entity.legProgress(partialTick);
        if (entity.hasLegs()) {
            pose.translate(0.0D, FalconRocketRenderer.liftAtBlocks(legs), 0.0D); // smooth lift onto the leg feet
        }
        FalconRocketRenderer.render(pose, buffer, light, new FalconRocketRenderer.State(
                entity.gridFins(), entity.finAngle() / FalconAscentEntity.FIN_OPEN,
                entity.hasLegs(), legs, false));
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FalconAscentEntity entity) {
        return com.chazweimer.spacexworks.SpaceXWorks.id("textures/block/falcon_vehicle.png");
    }
}
