package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * Starship launch console menu. Opened from a launch console that is not linked to a Falcon strongback and has a
 * Pad B fabricator within the console link range. The server stays authoritative: the screen only reads these synced
 * values and sends the two buttons, which call the same {@link StarshipFueling#start()} and
 * {@link PadFabricatorBlockEntity#startLaunch()} the operator test commands use.
 *
 * <p>Container data travels as signed shorts, so 32-bit amounts are split into high/low 16-bit halves.
 */
public final class StarshipConsoleMenu extends AbstractContainerMenu {
    public static final int BUTTON_FUEL = 0;
    public static final int BUTTON_LAUNCH = 1;

    public static final int DATA_COUNT = 28;
    /** Console link range (locked 128 blocks, same dimension). */
    public static final int RANGE = com.chazweimer.spacexworks.falcon.ConsoleLink.MAX_DISTANCE;

    public static final int F_BOOSTER = 1;
    public static final int F_SHIP = 2;
    public static final int F_COMPLETE = 4;
    public static final int F_FLIGHT = 8;

    private final LaunchConsoleBlockEntity console;
    private final PadFabricatorBlockEntity pad;
    private final int[] data = new int[DATA_COUNT];
    private double lastFlightY = Double.NaN;
    private int lastSpeed;
    private long lastSampleTick = Long.MIN_VALUE;

    public StarshipConsoleMenu(int id, Inventory inventory, LaunchConsoleBlockEntity console, PadFabricatorBlockEntity pad) {
        super(com.chazweimer.spacexworks.registry.ModFalcon.STARSHIP_CONSOLE_MENU.get(), id);
        this.console = console;
        this.pad = pad;
        addDataSlots(new ContainerData() {
            @Override
            public int get(int index) {
                return serverValue(index);
            }

            @Override
            public void set(int index, int value) {
                data[index] = value;
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        });
    }

    public static StarshipConsoleMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos consolePos = buf.readBlockPos();
        BlockPos padPos = buf.readBlockPos();
        var level = inventory.player.level();
        BlockEntity c = level.getBlockEntity(consolePos);
        BlockEntity p = level.getBlockEntity(padPos);
        if (c instanceof LaunchConsoleBlockEntity console && p instanceof PadFabricatorBlockEntity pad) {
            return new StarshipConsoleMenu(id, inventory, console, pad);
        }
        throw new IllegalStateException("Starship console or Pad B fabricator is not loaded");
    }

    /** Nearest Pad B fabricator within {@link #RANGE} of the console, or null. */
    public static PadFabricatorBlockEntity findPad(net.minecraft.world.level.Level level, BlockPos console) {
        if (!(level instanceof ServerLevel server)) return null;
        PadFabricatorBlockEntity best = null;
        double bestDist = Double.MAX_VALUE;
        int cx0 = (console.getX() - RANGE) >> 4, cx1 = (console.getX() + RANGE) >> 4;
        int cz0 = (console.getZ() - RANGE) >> 4, cz1 = (console.getZ() + RANGE) >> 4;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                if (!server.hasChunk(cx, cz)) continue;
                for (BlockEntity be : server.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof PadFabricatorBlockEntity f) {
                        double d = f.getBlockPos().distSqr(console);
                        if (d <= (double) RANGE * RANGE && d < bestDist) {
                            best = f;
                            bestDist = d;
                        }
                    }
                }
            }
        }
        return best;
    }

    private StarshipFlightEntity flight() {
        if (pad == null || !(pad.getLevel() instanceof ServerLevel server)) return null;
        BlockPos bp = pad.boosterPos();
        AABB box = new AABB(bp).inflate(16, 512, 16);
        StarshipFlightEntity best = null;
        for (StarshipFlightEntity e : server.getEntitiesOfClass(StarshipFlightEntity.class, box)) {
            if (e.pad().distSqr(bp) <= 4) {
                if (best == null || e.getY() > best.getY()) best = e;
            }
        }
        return best;
    }

    private int serverValue(int index) {
        if (pad == null) return 0;
        StarshipStageBlockEntity b = pad.booster();
        StarshipStageBlockEntity s = pad.ship();
        StarshipFlightEntity fl = flight();
        long now = pad.getLevel() == null ? 0 : pad.getLevel().getGameTime();
        if (now != lastSampleTick) {
            lastSampleTick = now;
            if (fl != null) {
                if (!Double.isNaN(lastFlightY)) {
                    lastSpeed = (int) Math.round(Math.abs(fl.getY() - lastFlightY) * 20.0 * 10.0);
                }
                lastFlightY = fl.getY();
            } else {
                lastFlightY = Double.NaN;
                lastSpeed = 0;
            }
        }
        int flags = 0;
        if (b != null) flags |= F_BOOSTER;
        if (s != null) flags |= F_SHIP;
        if (pad.complete()) flags |= F_COMPLETE;
        if (fl != null) flags |= F_FLIGHT;
        int altitude = fl == null ? 0 : (int) Math.round(fl.getY() - pad.boosterPos().getY());
        int speed = fl == null ? 0 : lastSpeed;
        int energy = pad.energy();
        return switch (index) {
            case 0 -> flags;
            case 1 -> pad.fueling.step().ordinal();
            case 2 -> pad.fueling.ticks();
            case 3 -> StarshipConsoleLogic.scrubCode(pad.fueling.scrubReason());
            case 4 -> pad.fueling.scrubStep();
            case 5 -> pad.launchCountdown();
            case 6 -> energy >>> 16;
            case 7 -> energy & 0xFFFF;
            case 8 -> b == null ? 0 : b.lox() >>> 16;
            case 9 -> b == null ? 0 : b.lox() & 0xFFFF;
            case 10 -> b == null ? 0 : b.ch4() >>> 16;
            case 11 -> b == null ? 0 : b.ch4() & 0xFFFF;
            case 12 -> s == null ? 0 : s.lox() >>> 16;
            case 13 -> s == null ? 0 : s.lox() & 0xFFFF;
            case 14 -> s == null ? 0 : s.ch4() >>> 16;
            case 15 -> s == null ? 0 : s.ch4() & 0xFFFF;
            case 16 -> b == null ? 0 : b.engines();
            case 17 -> s == null ? 0 : s.engines();
            case 18 -> pad.carriageY();
            case 19 -> pad.arm(0) | (pad.arm(1) << 2);
            case 20 -> pad.boosterCatch();
            case 21 -> pad.shipCatch();
            case 22 -> fl == null ? -1 : fl.mode();
            case 23 -> altitude;
            case 24 -> speed;
            case 25 -> pad.built();
            case 26 -> b == null ? 0 : 1;
            case 27 -> s == null ? 0 : 1;
            default -> 0;
        };
    }

    private int d(int i) { return data[i]; }
    private static int join(int high, int low) { return ((high & 0xFFFF) << 16) | (low & 0xFFFF); }

    public int flags() { return d(0); }
    public int step() { return d(1); }
    public int ticks() { return d(2); }
    public int scrub() { return d(3); }
    public int scrubStep() { return d(4); }
    /** Signed: the countdown is -1 when idle, sent as a short. */
    public int countdown() { return (short) d(5); }
    public int energy() { return join(d(6), d(7)); }
    public int boosterLox() { return join(d(8), d(9)); }
    public int boosterCh4() { return join(d(10), d(11)); }
    public int shipLox() { return join(d(12), d(13)); }
    public int shipCh4() { return join(d(14), d(15)); }
    public int boosterEngines() { return d(16); }
    public int shipEngines() { return d(17); }
    public int carriageY() { return d(18); }
    public int arm(int i) { return (d(19) >> (2 * i)) & 3; }
    public int boosterCatch() { return d(20); }
    public int shipCatch() { return d(21); }
    public int flightMode() { return d(22) == 0 && (d(0) & F_FLIGHT) == 0 ? -1 : d(22); }
    public int altitude() { return d(23); }
    /** Tenths of blocks per second. */
    public int speedTenths() { return d(24); }
    public int built() { return d(25); }
    public boolean boosterPresent() { return (flags() & F_BOOSTER) != 0; }
    public boolean shipPresent() { return (flags() & F_SHIP) != 0; }
    public boolean inFlight() { return (flags() & F_FLIGHT) != 0; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (pad == null || !(player.level() instanceof ServerLevel)) return false;
        String msg;
        if (id == BUTTON_FUEL) {
            msg = pad.fueling.start();
        } else if (id == BUTTON_LAUNCH) {
            msg = pad.startLaunch();
        } else {
            return false;
        }
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(msg), false);
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return console != null && pad != null && console.stillValid(player) && !pad.isRemoved();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
