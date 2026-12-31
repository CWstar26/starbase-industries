package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.starship.StarshipFlightEntity;
import com.chazweimer.spacexworks.starship.StarshipSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** Starship in flight: stack, separated ship, separated booster, or a returning booster or ship. */
public final class StarshipFlightRenderer extends EntityRenderer<StarshipFlightEntity> {
    public StarshipFlightRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public boolean shouldRender(StarshipFlightEntity e, Frustum frustum, double x, double y, double z) {
        AABB box = new AABB(e.getX() - 16, e.getY() - 2, e.getZ() - 16, e.getX() + 16,
                e.getY() + StarshipSpec.STACK_HEIGHT + 16, e.getZ() + 16);
        return frustum.isVisible(box);
    }

    @Override
    public void render(StarshipFlightEntity e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        switch (e.mode()) {
            case StarshipFlightEntity.MODE_STACK -> {
                StarshipRenderer.booster(pose, buffer, light);
                pose.pushPose();
                pose.translate(0.0D, StarshipSpec.BOOSTER_HEIGHT, 0.0D);
                StarshipRenderer.ship(pose, buffer, light);
                pose.popPose();
            }
            case StarshipFlightEntity.MODE_BOOSTER_SEPARATED -> {
                StarshipRenderer.booster(pose, buffer, light);
                pose.pushPose();
                pose.translate(0.0D, StarshipSpec.BOOSTER_HEIGHT + e.shipLift() * 0.3D, 0.0D);
                StarshipRenderer.ship(pose, buffer, light);
                pose.popPose();
            }
            case StarshipFlightEntity.MODE_SHIP, StarshipFlightEntity.MODE_SHIP_RETURN -> StarshipRenderer.ship(pose, buffer, light);
            default -> StarshipRenderer.booster(pose, buffer, light);
        }
        pose.popPose();
        super.render(e, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(StarshipFlightEntity e) {
        return StarshipRenderer.STEEL;
    }
}
