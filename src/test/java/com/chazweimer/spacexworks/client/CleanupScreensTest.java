package com.chazweimer.spacexworks.client;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Cleanup milestone source checks (no Minecraft on the test classpath). */
class CleanupScreensTest {
    private static String src(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/" + path));
    }

    @Test
    void b3ScreensBlitTheirArt() throws Exception {
        String console = src("client/LaunchConsoleScreen.java");
        assertTrue(console.contains("textures/gui/launch_console_screen.png"));
        assertTrue(console.contains("graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256)"));
        String falcon = src("client/FalconVehicleScreen.java");
        assertTrue(falcon.contains("textures/gui/falcon_vehicle.png"));
        assertFalse(falcon.contains("0xFF8B8B8B"), "per-slot fills removed");
        assertTrue(src("client/TestStandScreen.java").contains("SpaceXWorks.id(\"textures/gui/test_stand.png\")"));
        for (String t : new String[] {"launch_console_screen", "falcon_vehicle", "test_stand"}) {
            assertTrue(Files.exists(Path.of("src/main/resources/assets/spacexworks/textures/gui/" + t + ".png")), t);
        }
    }

    @Test
    void gigaBayBarIs18By72() throws Exception {
        String bay = src("client/GigaBayScreen.java");
        assertTrue(bay.contains("FRAME_W = 18, FRAME_H = 72"));
        assertTrue(bay.contains("BAR_W = 16, BAR_H = 70"));
        assertTrue(bay.contains("FRAME_X + FRAME_W") && bay.contains("FRAME_Y + FRAME_H"), "tooltip covers the frame");
        assertTrue(bay.contains("FRAME_X = 153, FRAME_Y = 17"), "right edge on the existing well (x 170)");
    }

    @Test
    void creativeTabHasExpendableAndHidesIncompleteMerlin() throws Exception {
        String falcon = src("registry/ModFalcon.java");
        assertTrue(falcon.contains("expendable.set(ModComponents.EXPENDABLE.get(), net.minecraft.util.Unit.INSTANCE)"));
        assertTrue(falcon.contains("output.accept(expendable)"));
        String merlin = src("registry/ModMerlin.java");
        String creative = merlin.substring(merlin.indexOf("public static void addCreative"));
        assertFalse(creative.contains("output.accept(INCOMPLETE.get())"));
    }

    @Test
    void rocketGoesOnOnlyThroughTheStrongbackSlot() throws Exception {
        String block = src("falcon/StrongbackBlock.java");
        assertFalse(block.contains("pos.relative(face)"), "no side-face placement fallback");
        assertFalse(block.contains("stack.shrink(1)"));
        assertTrue(block.contains("public static boolean placeRocket("));
        assertTrue(block.contains("applyComponentsFromItemStack(stack)"), "serial, engines and hardware restored");
        assertTrue(src("falcon/StrongbackMenu.java").contains("StrongbackBlock.placeRocket("));
        assertTrue(src("falcon/FalconVehicleItem.java").contains("return net.minecraft.world.InteractionResult.FAIL;"), "no hand placement");
    }

    @Test
    void backFacePortsUseStandardCapabilities() throws Exception {
        String reg = src("registry/ModFalcon.java");
        assertTrue(reg.contains("Capabilities.FluidHandler.BLOCK, STRONGBACK_BE.get(),"));
        assertTrue(reg.contains("Capabilities.EnergyStorage.BLOCK, STRONGBACK_BE.get(),"));
        String be = src("falcon/StrongbackBlockEntity.java");
        assertTrue(be.contains("side == pad.getOpposite()"), "back face only");
        assertTrue(be.contains("new net.neoforged.neoforge.energy.EnergyStorage(POWER_CAPACITY, POWER_CAPACITY, 0)"), "receive-only");
        assertTrue(be.contains("return net.neoforged.neoforge.fluids.FluidStack.EMPTY; // insert-only"));
        assertTrue(src("falcon/FalconVehicleBlockEntity.java").contains("private static final int TRANSFER_MB = 500;"));
    }

    @Test
    void strongbackScreenUsesTheArtBackground() throws Exception {
        String screen = src("client/StrongbackScreen.java");
        assertTrue(screen.contains("graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, 176, 194, 256, 256);"));
        assertTrue(screen.contains("SpaceXWorks.id(\"textures/gui/strongback.png\")"));
        assertTrue(screen.contains("LOX_X = 8, RP1_X = 32, POWER_X = 58,"), "bars inside the art's wells");
        assertTrue(screen.contains("TEXT_X = 76;"));
        assertTrue(screen.contains("LOX_TINT = 0xAAD7F5;"));
        assertFalse(screen.contains("graphics.fill("), "no placeholder panel fills");
        assertTrue(screen.contains("this.imageHeight = 194;"));
    }
}
