package com.chazweimer.spacexworks.client;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** vis-4: side-config panel title/arrow art and the full-bright fire render type (source checks: no Minecraft on the test classpath). */
class ScreenArtTest {
    private static String src(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/" + path));
    }

    @Test
    void sideConfigPanelUsesTitleAndArrowArt() throws Exception {
        String panel = src("client/SideConfigPanel.java");
        assertTrue(panel.contains("Component.translatable(\"gui.spacexworks.side_config\")"), "Q5 title");
        assertTrue(Files.readString(Path.of("src/main/resources/assets/spacexworks/lang/en_us.json"))
                .contains("\"gui.spacexworks.side_config\": \"Side configuration\""));
        assertFalse(panel.contains("\"<\"") || panel.contains("\">\""), "text arrows replaced by sprites");
        assertTrue(panel.contains("overLeft ? 208 : 200, 0, ARROW_W, ARROW_H"));
        assertTrue(panel.contains("overRight ? 224 : 216, 0, ARROW_W, ARROW_H"));
        assertTrue(panel.contains("ARROW_W = 7, ARROW_H = 11, ARROW_Y = TEXT_Y - 2"));
        assertTrue(panel.contains("LEFT_ARROW_X = NAME_X - 3 - ARROW_W, RIGHT_ARROW_X = NAME_X + NAME_W + 3"));
    }

    @Test
    void plumeAndSplashUseTheUnshadedFullBrightType() throws Exception {
        String types = src("client/FireRenderTypes.java");
        for (String c : new String[] {"RENDERTYPE_BEACON_BEAM_SHADER", "TRANSLUCENT_TRANSPARENCY", "NO_CULL", "COLOR_WRITE", "InventoryMenu.BLOCK_ATLAS"}) {
            assertTrue(types.contains(c), c);
        }
        String r = src("client/HorizontalTestStandRenderer.java");
        assertEquals(2, r.split("buffer.getBuffer\\(FireRenderTypes.FIRE\\)").length - 1, "plume and splash");
        assertFalse(r.contains("entityTranslucentEmissive"), "the old type shaded quads by their normal");
        assertTrue(r.contains("setOverlay(OverlayTexture.NO_OVERLAY)") && r.contains("setLight(LightTexture.FULL_BRIGHT)"));
    }
}
