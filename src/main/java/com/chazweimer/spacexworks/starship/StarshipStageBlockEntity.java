package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.registry.ModStarship;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Super Heavy booster or a Starship ship standing as one block (its model is drawn by a renderer).
 * Holds its mounted Raptors (count) and its CH4/LOX load.
 */
public final class StarshipStageBlockEntity extends BlockEntity {
    private final boolean ship;
    private int engines;
    private int lox;
    private int ch4;

    public StarshipStageBlockEntity(BlockPos pos, BlockState state) {
        super(ModStarship.STAGE_BE.get(), pos, state);
        this.ship = state.getBlock() instanceof StarshipStageBlock b && b.ship();
    }

    public boolean ship() { return ship; }
    public int engines() { return engines; }
    public int lox() { return lox; }
    public int ch4() { return ch4; }
    public int propellant() { return lox + ch4; }
    public int enginesNeeded() { return StarshipSpec.enginesFor(ship); }
    public boolean enginesReady() { return engines >= enginesNeeded(); }

    public int loxNeeded() { return StarshipSpec.loxShare(StarshipSpec.propellantFor(ship)); }
    public int ch4Needed() { return StarshipSpec.ch4Share(StarshipSpec.propellantFor(ship)); }
    public boolean fullLoad() { return lox >= loxNeeded() && ch4 >= ch4Needed(); }

    /** Mounts up to {@code count} tested Raptors. Returns how many were mounted. */
    public int mountEngines(int count) {
        int n = Math.max(0, Math.min(count, enginesNeeded() - engines));
        if (n > 0) { engines += n; sync(); }
        return n;
    }

    public void setEngines(int n) { engines = Math.max(0, Math.min(enginesNeeded(), n)); sync(); }

    public int fillLox(int mb) {
        int n = Math.max(0, Math.min(mb, loxNeeded() - lox));
        if (n > 0) { lox += n; sync(); }
        return n;
    }

    public int fillCh4(int mb) {
        int n = Math.max(0, Math.min(mb, ch4Needed() - ch4));
        if (n > 0) { ch4 += n; sync(); }
        return n;
    }

    public void setLoad(int lox, int ch4) {
        this.lox = Math.max(0, Math.min(loxNeeded(), lox));
        this.ch4 = Math.max(0, Math.min(ch4Needed(), ch4));
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Engines", engines);
        tag.putInt("Lox", lox);
        tag.putInt("Ch4", ch4);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        engines = Math.max(0, Math.min(enginesNeeded(), tag.getInt("Engines")));
        lox = Math.max(0, Math.min(loxNeeded(), tag.getInt("Lox")));
        ch4 = Math.max(0, Math.min(ch4Needed(), tag.getInt("Ch4")));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
