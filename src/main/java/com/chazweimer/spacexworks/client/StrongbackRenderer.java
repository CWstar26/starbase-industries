package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.falcon.LaunchPadBlock;
import com.chazweimer.spacexworks.falcon.LaunchStructure;
import com.chazweimer.spacexworks.falcon.StrongbackBlock;
import com.chazweimer.spacexworks.falcon.StrongbackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** A3: umbilical arms (block/strongback_umbilical) drawn from the strongback base at blocks 10, 40 and 52, facing the rocket. */
public final class StrongbackRenderer implements BlockEntityRenderer<StrongbackBlockEntity> {
    public static final ModelResourceLocation UMBILICAL = ModelResourceLocation.standalone(SpaceXWorks.id("block/strongback_umbilical"));

    public StrongbackRenderer(BlockEntityRendererProvider.Context context) {}

    /** Toward the rocket: the side whose pad centre (3 out, one down) is a grate tile; null when not on a pad. */
    @Nullable
    static Direction facing(Level level, BlockPos base) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var s = level.getBlockState(base.relative(d, LaunchStructure.STRONGBACK_OFFSET).below());
            if (s.getBlock() instanceof LaunchPadBlock && s.getValue(LaunchPadBlock.VARIANT) == LaunchPadBlock.Variant.GRATE) {
                return d;
            }
        }
        return null;
    }

    @Override
    public void render(StrongbackBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || be.getBlockState().getValue(StrongbackBlock.PART) != StrongbackBlock.Part.BASE) return;
        BlockPos base = be.getBlockPos();
        Direction face = facing(level, base);
        if (face == null) return;
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(UMBILICAL);
        var consumer = buffer.getBuffer(RenderType.cutout());
        for (int i = 0; i < LaunchStructure.UMBILICAL_BLOCKS.length; i++) {
            int dy = LaunchStructure.armDy(i);
            BlockPos at = base.above(dy);
            if (!(level.getBlockState(at).getBlock() instanceof StrongbackBlock)) continue;
            pose.pushPose();
            pose.translate(0.0, dy, 0.0);
            pose.translate(0.5, 0.0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - face.toYRot())); // model north -> toward the rocket
            pose.translate(-0.5, 0.0, -0.5);
            int l = LevelRenderer.getLightColor(level, at.relative(face));
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), consumer, null, model, 1.0F, 1.0F, 1.0F, l, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(StrongbackBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public AABB getRenderBoundingBox(StrongbackBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 1, p.getY(), p.getZ() - 1, p.getX() + 2, p.getY() + LaunchStructure.STRONGBACK_HEIGHT, p.getZ() + 2);
    }
}
