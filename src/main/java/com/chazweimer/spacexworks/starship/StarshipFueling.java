package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.fueling.FuelingNetwork;
import com.chazweimer.spacexworks.fueling.FuelingPumpBlockEntity;
import com.chazweimer.spacexworks.fueling.FuelingSequence;
import com.chazweimer.spacexworks.fueling.Phase2Tuning;
import com.chazweimer.spacexworks.fueling.TankFarmBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Phase 2 fueling sequence applied to a Starship stack on the OLM: purge, chilldown, propellant load (LOX and CH4
 * into both stages), engine chill, then ready. Lines run from the OLM's south face through cryo pipes and fueling
 * pumps to tank farm tanks. My choice, not locked: ports on the south face of the OLM at Y +2 (LOX), +5 (CH4),
 * +8 (LN2), same step times and LN2 amounts as Falcon.
 */
public final class StarshipFueling {
    private final PadFabricatorBlockEntity pad;
    private FuelingSequence.Step step = FuelingSequence.Step.IDLE;
    private int ticks;
    private int ln2Used;
    private int subcoolProp;
    private int subcoolUsed;
    private String scrub = "";
    /** Step ordinal that was running when the last scrub happened (0 = none). Display only, for the console checklist. */
    private int scrubStep;

    public StarshipFueling(PadFabricatorBlockEntity pad) {
        this.pad = pad;
    }

    public FuelingSequence.Step step() { return step; }
    public boolean ready() { return step == FuelingSequence.Step.READY; }

    /** TEST SHORTCUT ONLY: marks fueling complete. */
    public void testReady() {
        step = FuelingSequence.Step.READY;
        ticks = 0;
    }

    public void reset() {
        step = FuelingSequence.Step.IDLE;
        ticks = 0;
        scrub = "";
        scrubStep = 0;
    }

    public int ticks() { return ticks; }
    public String scrubReason() { return scrub; }
    public int scrubStep() { return scrubStep; }

    public String describe() {
        String s = step.label() + (step.active() ? " " + FuelingSequence.secondsLeft(step, ticks) + " s left" : "");
        return scrub.isEmpty() ? s : s + " (scrub: " + scrub + ")";
    }

    private BlockPos portStart(int y) {
        return pad.world(PadLayout.PAD_HALF + 1, y, 0);
    }

    public FuelingNetwork.Line loxLine(Level l) { return FuelingNetwork.traceFrom(l, portStart(2)); }
    public FuelingNetwork.Line ch4Line(Level l) { return FuelingNetwork.traceFrom(l, portStart(5)); }
    public FuelingNetwork.Line ln2Line(Level l) { return FuelingNetwork.traceFrom(l, portStart(8)); }

    public String lines(Level l) {
        return "LOX line: " + lineText(loxLine(l)) + "; CH4 line: " + lineText(ch4Line(l)) + "; LN2 line: " + lineText(ln2Line(l));
    }

    private static String lineText(FuelingNetwork.Line l) {
        int mb = 0;
        for (TankFarmBlockEntity t : l.tanks) mb += t.amount();
        return (l.connected ? "connected" : "not connected") + ", " + l.tanks.size() + " tanks (" + mb + " mB), "
                + l.pumps.size() + " pumps";
    }

    public String start() {
        if (step.active()) return "Fueling already running: " + describe();
        if (step == FuelingSequence.Step.READY) return "Fueling complete.";
        if (pad.booster() == null) return "No Super Heavy on the OLM.";
        step = FuelingSequence.Step.PURGE;
        ticks = 0;
        ln2Used = 0;
        scrub = "";
        scrubStep = 0;
        return "Starship fueling started: purge.";
    }

    private void scrub(String reason) {
        scrub = reason;
        scrubStep = step.ordinal();
        step = FuelingSequence.Step.IDLE;
        pad.announce("Scrub: " + reason + ". Propellant kept loaded.");
    }

    private static boolean ln2Tank(TankFarmBlockEntity t) { return t.isLn2(); }

    private int ln2Stored(Level l) {
        int n = 0;
        for (FuelingNetwork.Line line : new FuelingNetwork.Line[] {ln2Line(l), loxLine(l), ch4Line(l)}) {
            for (TankFarmBlockEntity t : line.tanks) if (ln2Tank(t)) n += t.amount();
        }
        return n;
    }

    private void drainLn2(Level l, int mb) {
        int left = mb;
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        for (FuelingNetwork.Line line : new FuelingNetwork.Line[] {ln2Line(l), loxLine(l), ch4Line(l)}) {
            for (TankFarmBlockEntity t : line.tanks) {
                if (left <= 0) return;
                if (!ln2Tank(t) || !seen.add(t.getBlockPos())) continue;
                left -= t.extract(left, true).getAmount();
            }
        }
    }

    private boolean drawLn2(Level l, int total, int stepTicks) {
        int owed = FuelingSequence.ln2Owed(total, ticks, stepTicks);
        int want = owed - ln2Used;
        if (want <= 0) return true;
        if (ln2Stored(l) < want) {
            scrub("LN2 shortage");
            return false;
        }
        ln2Used += want;
        drainLn2(l, want);
        return true;
    }

    private boolean linesOk(Level l) {
        FuelingNetwork.Line lox = loxLine(l);
        FuelingNetwork.Line ch4 = ch4Line(l);
        boolean loxOk = lox.connected && lox.hasPump() && lox.tanks.stream().anyMatch(FuelingNetwork::isLoxTank);
        boolean ch4Ok = ch4.connected && ch4.hasPump() && ch4.tanks.stream().anyMatch(FuelingNetwork::isMethaneTank);
        if (!loxOk || !ch4Ok) {
            scrub("flow");
            return false;
        }
        if (lox.poweredPump() == null || ch4.poweredPump() == null) {
            scrub("pressure");
            return false;
        }
        return true;
    }

    private int move(FuelingNetwork.Line line, boolean lox, int want, StarshipStageBlockEntity booster, StarshipStageBlockEntity ship) {
        if (want <= 0) return 0;
        FuelingPumpBlockEntity pump = line.poweredPump();
        if (pump == null) return 0;
        int moved = 0;
        for (TankFarmBlockEntity tank : line.tanks) {
            if (moved >= want) break;
            boolean match = lox ? FuelingNetwork.isLoxTank(tank) : FuelingNetwork.isMethaneTank(tank);
            if (!match) continue;
            FluidStack got = tank.extract(want - moved, false);
            if (got.isEmpty()) continue;
            int accepted = 0;
            int a = lox ? booster.fillLox(got.getAmount()) : booster.fillCh4(got.getAmount());
            accepted += a;
            if (ship != null && accepted < got.getAmount()) {
                accepted += lox ? ship.fillLox(got.getAmount() - accepted) : ship.fillCh4(got.getAmount() - accepted);
            }
            if (accepted > 0) tank.extract(accepted, true);
            moved += accepted;
        }
        if (moved > 0) {
            pump.usePower();
            pump.noteMoved(moved);
        }
        return moved;
    }

    public void tick(Level level) {
        if (!(level instanceof ServerLevel) || !step.active()) return;
        ticks++;
        switch (step) {
            case PURGE -> {
                if (!drawLn2(level, Phase2Tuning.PURGE_LN2_MB, Phase2Tuning.PURGE_TICKS)) return;
            }
            case CHILLDOWN -> {
                if (!drawLn2(level, Phase2Tuning.CHILLDOWN_LN2_MB, Phase2Tuning.CHILLDOWN_TICKS)) return;
            }
            case LOAD -> {
                if (ticks % 20 == 1 && !linesOk(level)) return;
                StarshipStageBlockEntity b = pad.booster();
                StarshipStageBlockEntity s = pad.ship();
                if (b == null) {
                    scrub("flow");
                    return;
                }
                int needLox = Math.max(0, b.loxNeeded() - b.lox()) + (s == null ? 0 : Math.max(0, s.loxNeeded() - s.lox()));
                int needCh4 = Math.max(0, b.ch4Needed() - b.ch4()) + (s == null ? 0 : Math.max(0, s.ch4Needed() - s.ch4()));
                int moved = 0;
                moved += move(loxLine(level), true, Math.min(needLox, Phase2Tuning.PUMP_MB_PER_TICK), b, s);
                moved += move(ch4Line(level), false, Math.min(needCh4, Phase2Tuning.PUMP_MB_PER_TICK), b, s);
                if (moved > 0) {
                    subcoolProp += moved;
                    int owed = FuelingSequence.subcoolLn2(subcoolProp);
                    int want = owed - subcoolUsed;
                    if (want > 0) {
                        if (ln2Stored(level) < want) {
                            scrub("LN2 shortage");
                            return;
                        }
                        subcoolUsed += want;
                        drainLn2(level, want);
                    }
                }
                boolean full = b.fullLoad() && (s == null || s.fullLoad());
                if (ticks >= step.lengthTicks() && !full) {
                    if (moved <= 0 && ticks > step.lengthTicks() + Phase2Tuning.FLOW_GRACE_TICKS) scrub("propellant shortage");
                    return;
                }
            }
            default -> { }
        }
        if (ticks >= step.lengthTicks()) {
            FuelingSequence.Step next = step.next();
            step = next;
            ticks = 0;
            ln2Used = 0;
            if (step == FuelingSequence.Step.READY) {
                pad.announce("Starship fueling complete: CH4/LOX loaded, engines chilled.");
            }
        }
    }

    public void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putString("Step", step.name());
        t.putInt("Ticks", ticks);
        t.putString("Scrub", scrub);
        t.putInt("ScrubStep", scrubStep);
        tag.put("StarshipFueling", t);
    }

    public void load(CompoundTag tag) {
        if (!tag.contains("StarshipFueling")) return;
        CompoundTag t = tag.getCompound("StarshipFueling");
        try {
            step = FuelingSequence.Step.valueOf(t.getString("Step"));
        } catch (IllegalArgumentException e) {
            step = FuelingSequence.Step.IDLE;
        }
        ticks = t.getInt("Ticks");
        scrub = t.getString("Scrub");
        scrubStep = t.getInt("ScrubStep");
    }
}
