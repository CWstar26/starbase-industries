package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.starship.PadFabricatorBlockEntity;
import com.chazweimer.spacexworks.starship.PadLayout;
import com.chazweimer.spacexworks.starship.StarshipSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** Draws the chopstick carriage and its two 27-block arms at the carriage height, in each arm's state. */
public final class PadFabricatorRenderer implements BlockEntityRenderer<PadFabricatorBlockEntity> {
    public PadFabricatorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(PadFabricatorBlockEntity f, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        if (!f.towerReady()) return;
        BlockPos here = f.getBlockPos();
        pose.pushPose();
        // carriage frame on the tower's south face
        int y = f.carriageY();
        boxWorld(f, pose, buffer, light, here, -PadLayout.TOWER_HALF, y, PadLayout.TOWER_CENTER_Z + PadLayout.TOWER_HALF,
                PadLayout.TOWER_HALF + 1, y + 3, PadLayout.TOWER_CENTER_Z + PadLayout.TOWER_HALF + 2, 200, 170, 60);
        double zStart = PadLayout.TOWER_CENTER_Z + PadLayout.TOWER_HALF + 2;
        double zEnd = zStart + PadLayout.ARM_LENGTH;
        double gapOpen = StarshipSpec.WIDTH / 2.0 + 2.5;
        double gapPartial = StarshipSpec.WIDTH / 2.0 + 1.0;
        double gapClosed = StarshipSpec.WIDTH / 2.0 - 0.2;
        for (int i = 0; i < 2; i++) {
            int st = f.arm(i);
            double gap = st == 2 ? gapClosed : st == 1 ? gapPartial : gapOpen;
            double x0 = i == 0 ? -gap - 1 : gap;
            boxWorld(f, pose, buffer, light, here, x0, y + 0.5, zStart, x0 + 1, y + 2.5, zEnd, 220, 190, 70);
        }
        pose.popPose();
    }

    /** Draws a box given in layout coordinates, rotated with the fabricator facing. */
    private static void boxWorld(PadFabricatorBlockEntity f, PoseStack pose, MultiBufferSource buffer, int light, BlockPos here,
                                 double x0, double y0, double z0, double x1, double y1, double z1, int r, int g, int b) {
        double[] a = rot(f, x0, z0);
        double[] c = rot(f, x1, z1);
        double ox = -here.getX();
        double oz = -here.getZ();
        StarshipRenderer.box(pose, buffer, light,
                Math.min(a[0], c[0]) + ox, y0 - here.getY(), Math.min(a[1], c[1]) + oz,
                Math.max(a[0], c[0]) + ox, y1 - here.getY(), Math.max(a[1], c[1]) + oz, r, g, b);
    }

    private static double[] rot(PadFabricatorBlockEntity f, double x, double z) {
        BlockPos o = f.origin();
        return switch (f.facing()) {
            case SOUTH -> new double[] {o.getX() - x, o.getZ() - z};
            case EAST -> new double[] {o.getX() - z, o.getZ() + x};
            case WEST -> new double[] {o.getX() + z, o.getZ() - x};
            default -> new double[] {o.getX() + x, o.getZ() + z};
        };
    }

    @Override
    public boolean shouldRenderOffScreen(PadFabricatorBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 256; }

    @Override
    public AABB getRenderBoundingBox(PadFabricatorBlockEntity f) {
        BlockPos o = f.origin();
        return new AABB(o.getX() - 48, o.getY() - 16, o.getZ() - 48, o.getX() + 48, o.getY() + 170, o.getZ() + 48);
    }
}
