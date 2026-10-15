package com.chazweimer.spacexworks.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Plume and splash render type: block atlas, translucent blend, no culling, no depth write, sorted, and a shader with
 * no directional (normal) shading and no lightmap, so the art shows at its own colour (truly full-bright).
 * entityTranslucentEmissive skipped the lightmap but still darkened each quad by its normal (the dim, brownish splash).
 */
public final class FireRenderTypes extends RenderType {
    private FireRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
            Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    public static final RenderType FIRE = create("spacexworks_fire", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1536, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_BEACON_BEAM_SHADER)
                    .setTextureState(new TextureStateShard(InventoryMenu.BLOCK_ATLAS, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));
}
