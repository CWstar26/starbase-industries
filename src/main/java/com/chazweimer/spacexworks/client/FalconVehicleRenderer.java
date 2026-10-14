package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.falcon.FalconVehicleBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** On the pad and landed (A2): the full-size Falcon 9 on the vehicle block. Rendering only; collision unchanged. */
public final class FalconVehicleRenderer implements BlockEntityRenderer<FalconVehicleBlockEntity> {
    public FalconVehicleRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(FalconVehicleBlockEntity vehicle, float partialTick, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        boolean landed = vehicle.legsDeployed();
        // The vehicle block is an opaque cube, so its own packed light is 0 (black rocket); light from the block above.
        if (vehicle.getLevel() != null) {
            light = net.minecraft.client.renderer.LevelRenderer.getLightColor(vehicle.getLevel(), vehicle.getBlockPos().above());
        }
        pose.pushPose();
        if (landed && vehicle.renderLegs()) {
            pose.translate(0.0, FalconRocketRenderer.landedLiftBlocks(), 0.0); // feet on the ground
        }
        FalconRocketRenderer.render(pose, buffer, light, new FalconRocketRenderer.State(
                vehicle.renderGridFins(), landed ? 1.0F : 0.0F, vehicle.renderLegs(), landed ? 1.0F : 0.0F, landed));
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(FalconVehicleBlockEntity vehicle) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public AABB getRenderBoundingBox(FalconVehicleBlockEntity vehicle) {
        double w = FalconRocketRenderer.layout() == null ? 1.0 : FalconRocketRenderer.layout().scale();
        var p = vehicle.getBlockPos();
        double c = (w - 1.0) / 2.0;
        return new AABB(p.getX() - c, p.getY(), p.getZ() - c, p.getX() + 1 + c,
                p.getY() + Math.max(1.0, FalconRocketRenderer.heightBlocks()), p.getZ() + 1 + c);
    }
}
