package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.falcon.RocketLayout;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.util.function.Consumer;

/**
 * A2: the full-size Falcon 9 (3 wide, 57 tall) built from Graphics Lead's models/rocket/rocket_layout.json.
 * Nothing about placement is hard-coded: offsets, repeats, Y rotations, hinge pivots, angles and scale all come from
 * the layout. A part whose model json is missing is drawn as a placeholder box sized from the layout.
 * Pose convention: the caller's pose is at the min corner of the block the rocket stands on; the rocket axis is
 * that block's centre column.
 */
public final class FalconRocketRenderer {
    public static final ResourceLocation LAYOUT = SpaceXWorks.id("models/rocket/rocket_layout.json");

    @Nullable
    private static RocketLayout layout;

    private FalconRocketRenderer() {}

    /** What to draw. Progress values are 0..1 (fins folded->open, legs stowed->deployed). */
    public record State(int gridFins, float finProgress, boolean legs, float legProgress, boolean landed) {}

    /** Landed booster lift in blocks (leg feet on the ground), from the layout + leg model geometry. */
    private static double landedLift;
    private static java.util.List<double[]> legCorners = java.util.List.of();

    /** Re-read on every model reload; registers only part models whose json exists (no missing-model log lines). */
    public static void reload(ResourceManager resources, Consumer<ModelResourceLocation> register) {
        layout = null;
        landedLift = 0.0;
        try (Reader r = resources.openAsReader(LAYOUT)) {
            layout = RocketLayout.parse(r);
        } catch (Exception e) {
            SpaceXWorks.LOGGER.warn("Falcon rocket layout {} not readable, rocket renders nothing: {}", LAYOUT, e.toString());
            return;
        }
        for (RocketLayout.Part p : layout.parts()) {
            registerIfPresent(resources, p.model(), register);
        }
        if (layout.gridFin() != null) registerIfPresent(resources, layout.gridFin().model(), register);
        if (layout.landingLeg() != null) {
            registerIfPresent(resources, layout.landingLeg().model(), register);
            java.util.List<double[]> corners = java.util.List.of();
            ResourceLocation leg = ResourceLocation.tryParse(layout.landingLeg().model());
            if (leg != null) {
                try (Reader r = resources.openAsReader(leg.withPath(p -> "models/" + p + ".json"))) {
                    corners = RocketLayout.modelCorners(com.google.gson.JsonParser.parseReader(r).getAsJsonObject());
                } catch (Exception ignored) {
                    // missing leg model: lift falls back to the layout's px_range
                }
            }
            legCorners = corners;
            landedLift = layout.landedLiftBlocks(corners);
        }
    }

    /** Flight lift for the current leg progress (0 with no layout). */
    public static double liftAtBlocks(float legProgress) {
        RocketLayout l = layout;
        return l == null ? 0.0 : l.liftAtBlocks(legCorners, legProgress);
    }

    public static double landedLiftBlocks() {
        return landedLift;
    }

    private static void registerIfPresent(ResourceManager resources, String model, Consumer<ModelResourceLocation> register) {
        ResourceLocation id = ResourceLocation.tryParse(model);
        if (id == null) return;
        if (resources.getResource(id.withPath(p -> "models/" + p + ".json")).isPresent()) {
            register.accept(ModelResourceLocation.standalone(id));
        } else {
            SpaceXWorks.LOGGER.info("Falcon rocket part {} has no model yet; drawing a placeholder box", model);
        }
    }

    @Nullable
    public static RocketLayout layout() {
        return layout;
    }

    /** World height of the stack in blocks (for render bounding boxes). */
    public static double heightBlocks() {
        RocketLayout l = layout;
        return l == null ? 1.0 : l.topUnits() * l.scale();
    }

    public static void render(PoseStack pose, MultiBufferSource buffer, int light, State state) {
        RocketLayout l = layout;
        if (l == null) return;
        float s = (float) l.scale();
        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.scale(s, s, s);
        pose.translate(-0.5F, 0.0F, -0.5F);
        for (RocketLayout.Part p : state.landed() ? l.landedParts() : l.parts()) {
            if (p.hiddenUnderFairing()) continue; // enclosed by the fairing; not visible from outside
            for (double y : p.ys()) {
                for (double rot : p.rotationsY()) {
                    pose.pushPose();
                    aboutAxis(pose, rot);
                    pose.translate(0.0, y, 0.0);
                    pose.scale(1.0F, (float) p.yScale(), 1.0F);
                    draw(pose, buffer, light, p.model(), 1.0, 1.0 / p.yScale() * p.size()[1], 1.0, p.size());
                    pose.popPose();
                }
            }
        }
        if (l.gridFin() != null && state.gridFins() > 0) {
            hinged(pose, buffer, light, l.gridFin(), Math.min(state.gridFins(), l.gridFin().count()), state.finProgress());
        }
        if (l.landingLeg() != null && state.legs()) {
            hinged(pose, buffer, light, l.landingLeg(), l.landingLeg().count(), state.legProgress());
        }
        pose.popPose();
    }

    private static void hinged(PoseStack pose, MultiBufferSource buffer, int light, RocketLayout.Animated a, int copies, float progress) {
        float angle = (float) a.angle(progress);
        double[] pv = a.pivot();
        int n = Math.min(copies, a.rotationsY().size());
        for (int i = 0; i < n; i++) {
            pose.pushPose();
            aboutAxis(pose, a.rotationsY().get(i));
            pose.translate(0.0, a.yOffset(), 0.0);
            pose.translate(pv[0], pv[1], pv[2]);
            pose.mulPose(switch (a.axis()) {
                case 'y' -> Axis.YP.rotationDegrees(angle);
                case 'z' -> Axis.ZP.rotationDegrees(angle);
                default -> Axis.XP.rotationDegrees(angle);
            });
            pose.translate(-pv[0], -pv[1], -pv[2]);
            double[] size = a.size();
            draw(pose, buffer, light, a.model(), size[0], size[1], size[2], size);
            pose.popPose();
        }
    }

    private static void aboutAxis(PoseStack pose, double degrees) {
        if (degrees == 0.0) return;
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees((float) degrees));
        pose.translate(-0.5F, 0.0F, -0.5F);
    }

    private static void draw(PoseStack pose, MultiBufferSource buffer, int light, String model,
                             double bx, double by, double bz, double[] size) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation id = ResourceLocation.tryParse(model);
        BakedModel baked = id == null ? null : mc.getModelManager().getModel(ModelResourceLocation.standalone(id));
        if (baked == null || baked == mc.getModelManager().getMissingModel()) {
            // Placeholder: a white box sized from the layout, centred on the part's X/Z footprint.
            pose.pushPose();
            pose.translate((1.0 - bx) / 2.0, 0.0, (1.0 - bz) / 2.0);
            pose.scale((float) bx, (float) by, (float) bz);
            mc.getBlockRenderer().renderSingleBlock(Blocks.WHITE_CONCRETE.defaultBlockState(), pose, buffer, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            return;
        }
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffer.getBuffer(RenderType.cutout()), null, baked,
                1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
    }
}
