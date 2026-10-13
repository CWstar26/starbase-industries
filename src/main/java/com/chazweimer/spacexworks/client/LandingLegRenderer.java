package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;

/** Q42: four landing legs on the one-block booster, hinged about X at Graphics Lead's pivot. */
public final class LandingLegRenderer {
    private LandingLegRenderer() {}

    public static final ModelResourceLocation MODEL = ModelResourceLocation.standalone(SpaceXWorks.id("block/landing_leg"));

    /** Hinge pivot in blocks, block-local (f9fdc33). */
    public static final float PIVOT_X = 0.5F, PIVOT_Y = 0.125F, PIVOT_Z = -0.03F;
    public static final int LEG_COUNT = 4;

    /** Pose at the block's min corner. Copies at Y 0/90/180/270 about the block centre, hinged by {@code angle}. */
    public static void render(PoseStack pose, MultiBufferSource buffer, int light, float angle) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(MODEL);
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        var consumer = buffer.getBuffer(RenderType.cutout());
        for (int i = 0; i < LEG_COUNT; i++) {
            pose.pushPose();
            pose.translate(0.5F, 0.0F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(90.0F * i));
            pose.translate(-0.5F, 0.0F, -0.5F);
            pose.translate(PIVOT_X, PIVOT_Y, PIVOT_Z);
            pose.mulPose(Axis.XP.rotationDegrees(angle));
            pose.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z);
            renderer.renderModel(pose.last(), consumer, null, model, 1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
