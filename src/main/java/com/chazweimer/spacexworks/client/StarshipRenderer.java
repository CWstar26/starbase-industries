package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.starship.StarshipSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * First-pass Starship models: plain stainless boxes sized from {@link StarshipSpec} (1:1: 9 wide, booster 72, ship 52).
 * Chaz may replace them. Pose origin: bottom centre of the vehicle.
 */
public final class StarshipRenderer {
    public static final ResourceLocation STEEL = SpaceXWorks.id("textures/block/starship_steel.png");

    private StarshipRenderer() {}

    public static void booster(PoseStack pose, MultiBufferSource buffer, int light) {
        double w = StarshipSpec.WIDTH;
        double h = StarshipSpec.BOOSTER_HEIGHT;
        box(pose, buffer, light, -w / 2, 0, -w / 2, w / 2, h - 2, w / 2, 225, 230, 236);
        // engine skirt, slightly darker
        box(pose, buffer, light, -w / 2 - 0.1, 0, -w / 2 - 0.1, w / 2 + 0.1, 3, w / 2 + 0.1, 120, 126, 134);
        // grid fins near the top
        double f = w / 2;
        box(pose, buffer, light, -f - 2, h - 8, -0.5, -f, h - 4, 0.5, 70, 74, 80);
        box(pose, buffer, light, f, h - 8, -0.5, f + 2, h - 4, 0.5, 70, 74, 80);
        box(pose, buffer, light, -0.5, h - 8, -f - 2, 0.5, h - 4, -f, 70, 74, 80);
        box(pose, buffer, light, -0.5, h - 8, f, 0.5, h - 4, f + 2, 70, 74, 80);
        // hot staging ring
        box(pose, buffer, light, -w / 2 + 0.5, h - 2, -w / 2 + 0.5, w / 2 - 0.5, h, w / 2 - 0.5, 90, 94, 100);
    }

    public static void ship(PoseStack pose, MultiBufferSource buffer, int light) {
        double w = StarshipSpec.WIDTH;
        double h = StarshipSpec.SHIP_HEIGHT;
        double nose = Math.max(4, h * 0.25);
        box(pose, buffer, light, -w / 2, 0, -w / 2, w / 2, h - nose, w / 2, 232, 236, 240);
        int steps = 4;
        for (int i = 0; i < steps; i++) {
            double y0 = h - nose + nose * i / steps;
            double y1 = h - nose + nose * (i + 1) / steps;
            double half = (w / 2) * (1.0 - (i + 0.5) / steps);
            box(pose, buffer, light, -half, y0, -half, half, y1, half, 232, 236, 240);
        }
        // flaps
        double f = w / 2;
        box(pose, buffer, light, -f - 1.5, 1, -0.4, -f, h * 0.3, 0.4, 60, 64, 70);
        box(pose, buffer, light, f, 1, -0.4, f + 1.5, h * 0.3, 0.4, 60, 64, 70);
        box(pose, buffer, light, -f - 1.2, h - nose - 6, -0.4, -f, h - nose - 1, 0.4, 60, 64, 70);
        box(pose, buffer, light, f, h - nose - 6, -0.4, f + 1.2, h - nose - 1, 0.4, 60, 64, 70);
    }

    public static void box(PoseStack pose, MultiBufferSource buffer, int light,
                           double x0, double y0, double z0, double x1, double y1, double z1, int r, int g, int b) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entitySolid(STEEL));
        PoseStack.Pose p = pose.last();
        float ax = (float) x0, ay = (float) y0, az = (float) z0, bx = (float) x1, by = (float) y1, bz = (float) z1;
        quad(vc, p, light, r, g, b, 0, 0, -1, ax, ay, az, bx, ay, az, bx, by, az, ax, by, az);
        quad(vc, p, light, r, g, b, 0, 0, 1, bx, ay, bz, ax, ay, bz, ax, by, bz, bx, by, bz);
        quad(vc, p, light, r, g, b, -1, 0, 0, ax, ay, bz, ax, ay, az, ax, by, az, ax, by, bz);
        quad(vc, p, light, r, g, b, 1, 0, 0, bx, ay, az, bx, ay, bz, bx, by, bz, bx, by, az);
        quad(vc, p, light, r, g, b, 0, 1, 0, ax, by, az, bx, by, az, bx, by, bz, ax, by, bz);
        quad(vc, p, light, r, g, b, 0, -1, 0, ax, ay, bz, bx, ay, bz, bx, ay, az, ax, ay, az);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose p, int light, int r, int g, int b, float nx, float ny, float nz,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        v(vc, p, light, r, g, b, nx, ny, nz, x0, y0, z0, 0, 1);
        v(vc, p, light, r, g, b, nx, ny, nz, x1, y1, z1, 1, 1);
        v(vc, p, light, r, g, b, nx, ny, nz, x2, y2, z2, 1, 0);
        v(vc, p, light, r, g, b, nx, ny, nz, x3, y3, z3, 0, 0);
    }

    private static void v(VertexConsumer vc, PoseStack.Pose p, int light, int r, int g, int b, float nx, float ny, float nz,
                          float x, float y, float z, float u, float vv) {
        vc.addVertex(p, x, y, z).setColor(r, g, b, 255).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(p, nx, ny, nz);
    }
}
