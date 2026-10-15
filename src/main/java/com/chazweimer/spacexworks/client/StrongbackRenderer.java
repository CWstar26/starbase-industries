package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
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

    /** Cleanup: back-face input port plates (LOX on block 1 = base, RP-1 on block 4, power on block 7). */
    public static final ModelResourceLocation PORT_LOX = ModelResourceLocation.standalone(SpaceXWorks.id("block/strongback_port_lox"));
    public static final ModelResourceLocation PORT_RP1 = ModelResourceLocation.standalone(SpaceXWorks.id("block/strongback_port_rp1"));
    public static final ModelResourceLocation PORT_POWER = ModelResourceLocation.standalone(SpaceXWorks.id("block/strongback_port_power"));

    /** Toward the rocket: the side whose pad centre (3 out, one down) is a grate tile; null when not on a pad. */
    @Nullable
    static Direction facing(Level level, BlockPos base) {
        return StrongbackBlock.padDirection(level, base);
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
        Direction back = face.getOpposite();
        ModelResourceLocation[] ports = {PORT_LOX, PORT_RP1, PORT_POWER};
        for (com.chazweimer.spacexworks.falcon.StrongbackPorts.Port port : com.chazweimer.spacexworks.falcon.StrongbackPorts.Port.values()) {
            int dy = com.chazweimer.spacexworks.falcon.StrongbackPorts.dy(port);
            BlockPos at = base.above(dy);
            if (!(level.getBlockState(at).getBlock() instanceof StrongbackBlock)) continue;
            pose.pushPose();
            pose.translate(0.0, dy, 0.0);
            pose.translate(0.5, 0.0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - back.toYRot())); // model north -> away from the pad
            pose.translate(-0.5, 0.0, -0.5);
            int l = LevelRenderer.getLightColor(level, at.relative(back));
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), consumer, null,
                    mc.getModelManager().getModel(ports[port.ordinal()]), 1.0F, 1.0F, 1.0F, l, OverlayTexture.NO_OVERLAY);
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
