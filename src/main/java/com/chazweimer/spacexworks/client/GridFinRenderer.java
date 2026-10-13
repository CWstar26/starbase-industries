package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws the four grid fins (Graphics Lead's models/block/grid_fin.json) around a one-block booster. */
public final class GridFinRenderer {
    private GridFinRenderer() {}

    public static final ModelResourceLocation MODEL = ModelResourceLocation.standalone(SpaceXWorks.id("block/grid_fin"));

    /** Hinge pivot in blocks, block-local (the model's hinge edge). Moves when the full-height model lands. */
    public static final float PIVOT_X = 0.5F, PIVOT_Y = 0.875F, PIVOT_Z = 0.0F;

    /**
     * Pose is at the block's min corner. Each copy is turned 0/90/180/270 degrees about Y around the block centre,
     * then hinged about X at the pivot by {@code finAngle} (0 folded, 90 open outward to the north for copy 0).
     */
    public static void render(PoseStack pose, MultiBufferSource buffer, int light, int fins, float finAngle) {
        if (fins <= 0) {
            return;
        }
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(MODEL);
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        var consumer = buffer.getBuffer(RenderType.cutout());
        for (int i = 0; i < fins; i++) {
            pose.pushPose();
            pose.translate(0.5F, 0.0F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(90.0F * i));
            pose.translate(-0.5F, 0.0F, -0.5F);
            pose.translate(PIVOT_X, PIVOT_Y, PIVOT_Z);
            pose.mulPose(Axis.XP.rotationDegrees(finAngle));
            pose.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z);
            renderer.renderModel(pose.last(), consumer, null, model, 1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
