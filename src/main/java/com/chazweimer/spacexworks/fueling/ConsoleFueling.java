package com.chazweimer.spacexworks.fueling;

import com.chazweimer.spacexworks.falcon.FalconMessages;
import com.chazweimer.spacexworks.falcon.FalconVehicleBlockEntity;
import com.chazweimer.spacexworks.falcon.FlightLog;
import com.chazweimer.spacexworks.falcon.FlightLogBook;
import com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity;
import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.propellant.PropellantLoad;
import com.chazweimer.spacexworks.propellant.PropellantTier;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Phase 2 fueling sequence run by the launch console: purge, chilldown, propellant load, engine chill, then the
 * existing checklist and countdown. Propellant comes from the tank farm through fueling pumps and cryo pipes (or
 * any mod's pipes). Scrubs stop the sequence or countdown, show the reason on the console, and keep propellant loaded.
 */
public final class ConsoleFueling {
    private final LaunchConsoleBlockEntity console;
    private FuelingSequence.Step step = FuelingSequence.Step.IDLE;
    private int ticks;
    private FuelingSequence.Scrub scrub = FuelingSequence.Scrub.NONE;
    /** Step that was running when a scrub happened, resumed by the next start. */
    private FuelingSequence.Step resumeStep = FuelingSequence.Step.IDLE;
    private int resumeTicks;
    private boolean paused;
    private int ln2UsedInStep;
    private int loadNeedStart = -1;
    private int loadAboardStart;
    private long loadedAt = -1;
    private boolean warmed;
    private int pressureTicks;
    private int flowTicks;
    private int temperatureTicks;
    @Nullable private FuelingSequence.Scrub forced;

    public ConsoleFueling(LaunchConsoleBlockEntity console) {
        this.console = console;
    }

    public FuelingSequence.Step step() { return step; }
    public int ticks() { return ticks; }
    public FuelingSequence.Scrub scrub() { return scrub; }
    public boolean ready() { return step == FuelingSequence.Step.READY; }

    /** Console button / countdown request: starts or resumes fueling. Returns a message for the player. */
    public String start(ServerLevel server, @Nullable BlockPos base, @Nullable FalconVehicleBlockEntity vehicle) {
        if (step.active()) return "Fueling already running: " + step.label();
        if (step == FuelingSequence.Step.READY) return "Fueling complete";
        if (base == null) return "Console not linked to a strongback";
        if (vehicle == null) return "No Falcon mated to the strongback";
        if (!console.umbilicalsConnected()) return "Connect the umbilicals before fueling";
        if (vehicle.loxAmount() == 0 && vehicle.rp1Amount() == 0) {
            loadedAt = -1;
            warmed = false;
        }
        if (paused && resumeStep.active()) {
            step = resumeStep;
            ticks = resumeTicks;
        } else {
            step = FuelingSequence.Step.PURGE;
            ticks = 0;
            ln2UsedInStep = 0;
            loadNeedStart = -1;
        }
        paused = false;
        scrub = FuelingSequence.Scrub.NONE;
        pressureTicks = flowTicks = temperatureTicks = 0;
        if (!paused) ln2LineSeen = false;
        console.fuelingChanged();
        return "Fueling started: " + step.label();
    }

    /** Abort button: pauses fueling (propellant stays loaded). */
    public void pause() {
        if (!step.active()) return;
        resumeStep = step;
        resumeTicks = ticks;
        paused = true;
        step = FuelingSequence.Step.IDLE;
        console.fuelingChanged();
    }

    /** After liftoff, or when the rocket leaves: back to idle. */
    public void reset() {
        step = FuelingSequence.Step.IDLE;
        ticks = 0;
        scrub = FuelingSequence.Scrub.NONE;
        paused = false;
        resumeStep = FuelingSequence.Step.IDLE;
        loadedAt = -1;
        warmed = false;
        loadNeedStart = -1;
        ln2UsedInStep = 0;
    }

    /** TEST SHORTCUT ONLY: marks fueling complete so /spacexworks_test launch still reaches the countdown. */
    public void testSkipToReady() {
        step = FuelingSequence.Step.READY;
        ticks = 0;
        paused = false;
        scrub = FuelingSequence.Scrub.NONE;
    }

    /** TEST SHORTCUT ONLY: next check scrubs with this reason. */
    public void forceScrub(FuelingSequence.Scrub reason) { forced = reason; }

    /** TEST SHORTCUT ONLY: marks the rocket as loaded at {@code gameTime}. */
    public void setLoadedAt(long gameTime) { loadedAt = gameTime; warmed = false; }

    public long loadedAt() { return loadedAt; }

    private void scrub(ServerLevel server, FuelingSequence.Scrub reason, boolean countdownRunning) {
        scrub = reason;
        if (step.active()) {
            resumeStep = step;
            resumeTicks = ticks;
            paused = true;
        } else if (step == FuelingSequence.Step.READY) {
            // Loaded and waiting (or counting down): stay READY, propellant kept.
            paused = false;
        }
        if (step.active()) step = FuelingSequence.Step.IDLE;
        if (countdownRunning) console.abortCountdown();
        if (loadedAt < 0 && console.matedVehicle() != null
                && (console.matedVehicle().loxAmount() > 0 || console.matedVehicle().rp1Amount() > 0)) {
            loadedAt = server.getGameTime();
        }
        FlightLog.record(server, console.fuelingSerial(), FlightLogBook.Outcome.SCRUBBED);
        Component msg = Component.literal("Scrub: " + reason.label() + ". Propellant kept loaded.")
                .withStyle(net.minecraft.ChatFormatting.RED);
        FalconMessages.chat(server, console.getBlockPos(), msg);
        console.fuelingChanged();
    }

    /** Called every server tick by the console. */
    public void tick(Level level, @Nullable BlockPos base, @Nullable FalconVehicleBlockEntity vehicle, boolean countdownRunning) {
        if (!(level instanceof ServerLevel server)) return;
        long now = server.getGameTime();
        // An empty rocket has nothing to warm; never carry a previous rocket's timer into a new load.
        if (vehicle != null && (loadedAt >= 0 || warmed)
                && vehicle.loxAmount() == 0 && vehicle.rp1Amount() == 0) {
            loadedAt = -1;
            warmed = false;
            console.fuelingChanged();
        }
        // Warming: propellant loaded more than 10 minutes drops one grade.
        if (vehicle != null && loadedAt >= 0 && FuelingSequence.warmed(loadedAt, now, warmed)
                && (vehicle.loxAmount() > 0 || vehicle.rp1Amount() > 0)) {
            vehicle.dropOneGrade();
            warmed = true;
            FalconMessages.chat(server, console.getBlockPos(), Component.literal(
                    "Propellant warmed after 10 minutes: dropped one grade.").withStyle(net.minecraft.ChatFormatting.GOLD));
            console.fuelingChanged();
        }
        if (vehicle == null && (step.active() || step == FuelingSequence.Step.READY || paused)) {
            reset();
            console.fuelingChanged();
            return;
        }
        boolean watch = step.active() || countdownRunning;
        if (!FuelingNetwork.ln2Tanks(server, base == null ? console.getBlockPos() : base).isEmpty()) ln2LineSeen = true;
        if (!watch || base == null || vehicle == null) return;

        if (forced != null) {
            FuelingSequence.Scrub f = forced;
            forced = null;
            scrub(server, f, countdownRunning);
            return;
        }
        if (!console.umbilicalsConnected()) {
            scrub(server, FuelingSequence.Scrub.FLOW, countdownRunning);
            return;
        }
        if (countdownRunning || step == FuelingSequence.Step.READY) {
            // After loading: watch the lines for a broken pipe or dead pump until liftoff.
            if (checkLines(server, base, countdownRunning, false)) return;
            return;
        }

        ticks++;
        switch (step) {
            case PURGE -> {
                if (checkLines(server, base, false, false)) return;
                if (!drawLn2(server, base, Phase2Tuning.PURGE_LN2_MB, Phase2Tuning.PURGE_TICKS)) return;
            }
            case CHILLDOWN -> {
                if (checkLines(server, base, false, true)) return;
                if (!drawLn2(server, base, Phase2Tuning.CHILLDOWN_LN2_MB, Phase2Tuning.CHILLDOWN_TICKS)) return;
            }
            case LOAD -> {
                if (checkLines(server, base, false, false)) return;
                if (!load(server, base, vehicle)) return;
            }
            case ENGINE_CHILL -> {
                if (checkLines(server, base, false, true)) return;
            }
            default -> { return; }
        }
        if (step == FuelingSequence.Step.LOAD && ticks >= step.lengthTicks() && !vehicle.isFullLoad()) {
            // Past the planned 120 s and still not full: keep loading while propellant flows, else shortage scrub.
            if (movedThisTick <= 0 && ++shortageTicks >= Phase2Tuning.FLOW_GRACE_TICKS) {
                scrub(server, FuelingSequence.Scrub.PROPELLANT_SHORTAGE, false);
            }
            return;
        }
        if (ticks >= step.lengthTicks()) {
            FuelingSequence.Step next = step.next();
            if (step == FuelingSequence.Step.LOAD) {
                if (loadedAt < 0) loadedAt = now;
            }
            step = next;
            ticks = 0;
            ln2UsedInStep = 0;
            if (step == FuelingSequence.Step.READY) {
                FalconMessages.chat(server, console.getBlockPos(), Component.literal(
                        "Fueling complete: propellant loaded, engines chilled. Go for checklist and countdown."));
            }
            console.fuelingChanged();
        }
    }

    /**
     * Checks the propellant lines. Returns true if a scrub happened.
     * Flow: a line has no path with a pump. Pressure: the line's pump is short of power. Temperature: during
     * chilldown/engine chill the LN2 line is broken or its pump is unpowered.
     */
    private boolean checkLines(ServerLevel server, BlockPos base, boolean countdownRunning, boolean chillStep) {
        FuelingNetwork.Line lox = FuelingNetwork.loxLine(server, base);
        FuelingNetwork.Line rp1 = FuelingNetwork.rp1Line(server, base);
        boolean loxOk = lox.connected && lox.hasPump() && lox.tanks.stream().anyMatch(FuelingNetwork::isLoxTank);
        boolean rp1Ok = rp1.connected && rp1.hasPump() && rp1.tanks.stream().anyMatch(FuelingNetwork::isRp1Tank);
        if (!loxOk || !rp1Ok) {
            if (++flowTicks >= Phase2Tuning.FLOW_GRACE_TICKS) {
                scrub(server, FuelingSequence.Scrub.FLOW, countdownRunning);
                return true;
            }
        } else {
            flowTicks = 0;
        }
        boolean loxPowered = !loxOk || lox.poweredPump() != null;
        boolean rp1Powered = !rp1Ok || rp1.poweredPump() != null;
        List<FuelingPumpBlockEntity> ln2Pumps = FuelingNetwork.ln2Pumps(server, base);
        boolean ln2Powered = ln2Pumps.isEmpty() || ln2Pumps.stream().anyMatch(FuelingPumpBlockEntity::hasPower);
        if (chillStep) {
            if (!ln2LineSeen || !ln2Powered) {
                if (++temperatureTicks >= Phase2Tuning.TEMPERATURE_GRACE_TICKS) {
                    scrub(server, FuelingSequence.Scrub.TEMPERATURE, countdownRunning);
                    return true;
                }
            } else {
                temperatureTicks = 0;
            }
            if (!loxPowered || !rp1Powered) {
                if (++pressureTicks >= Phase2Tuning.PRESSURE_GRACE_TICKS) {
                    scrub(server, FuelingSequence.Scrub.PRESSURE, countdownRunning);
                    return true;
                }
            } else {
                pressureTicks = 0;
            }
        } else {
            if (!loxPowered || !rp1Powered || !ln2Powered) {
                if (++pressureTicks >= Phase2Tuning.PRESSURE_GRACE_TICKS) {
                    scrub(server, FuelingSequence.Scrub.PRESSURE, countdownRunning);
                    return true;
                }
            } else {
                pressureTicks = 0;
            }
        }
        return false;
    }

    /** Draws this tick's share of the step's LN2. */
    private boolean drawLn2(ServerLevel server, BlockPos base, int total, int stepTicks) {
        int owed = FuelingSequence.ln2Owed(total, ticks, stepTicks);
        int want = owed - ln2UsedInStep;
        if (want <= 0) return true;
        if (FuelingNetwork.ln2Stored(server, base) < want) {
            scrub(server, FuelingSequence.Scrub.LN2_SHORTAGE, false);
            return false;
        }
        useLn2Pump(server, base);
        ln2UsedInStep += FuelingNetwork.drainLn2(server, base, want);
        return true;
    }

    private void useLn2Pump(ServerLevel server, BlockPos base) {
        for (FuelingPumpBlockEntity p : FuelingNetwork.ln2Pumps(server, base)) {
            if (p.usePower()) { p.noteMoved(0); return; }
        }
    }

    private boolean load(ServerLevel server, BlockPos base, FalconVehicleBlockEntity vehicle) {
        int needLox = Math.max(0, PropellantLoad.loxMb() - vehicle.loxAmount());
        int needRp1 = Math.max(0, PropellantLoad.rp1Mb() - vehicle.rp1Amount());
        if (loadNeedStart < 0) {
            loadNeedStart = needLox + needRp1;
            loadAboardStart = vehicle.loxAmount() + vehicle.rp1Amount();
        }
        int target = loadAboardStart + FuelingSequence.pacedTarget(loadNeedStart, ticks);
        int aboard = vehicle.loxAmount() + vehicle.rp1Amount();
        int budget = Math.max(0, target - aboard);
        // Never exceed the pump rate per line.
        int moved = 0;
        if (budget > 0 && needLox + needRp1 > 0) {
            int loxShare = (int) Math.min(needLox, Math.round((double) budget * needLox / Math.max(1, needLox + needRp1)));
            int rp1Share = Math.min(needRp1, budget - loxShare);
            moved += moveLine(server, FuelingNetwork.loxLine(server, base), vehicle, true, Math.min(loxShare, Phase2Tuning.PUMP_MB_PER_TICK));
            moved += moveLine(server, FuelingNetwork.rp1Line(server, base), vehicle, false, Math.min(rp1Share, Phase2Tuning.PUMP_MB_PER_TICK));
        }
        movedThisTick = moved;
        if (moved > 0) shortageTicks = 0;
        if (moved > 0) {
            int ln2 = FuelingSequence.subcoolLn2(moved);
            // Count subcool LN2 owed cumulatively so rounding evens out.
            subcoolPropellant += moved;
            int owed = FuelingSequence.subcoolLn2(subcoolPropellant);
            int want = owed - subcoolUsed;
            if (want > 0) {
                if (FuelingNetwork.ln2Stored(server, base) < want) {
                    scrub(server, FuelingSequence.Scrub.LN2_SHORTAGE, false);
                    return false;
                }
                subcoolUsed += FuelingNetwork.drainLn2(server, base, want);
            }
        }
        return true;
    }

    /** An LN2 tank was seen on a line since the sequence started (an emptied LN2 tank no longer reads as LN2). */
    private boolean ln2LineSeen;
    private int movedThisTick;
    private int shortageTicks;
    private int subcoolPropellant;
    private int subcoolUsed;

    private int moveLine(ServerLevel server, FuelingNetwork.Line line, FalconVehicleBlockEntity vehicle, boolean lox, int want) {
        if (want <= 0) return 0;
        FuelingPumpBlockEntity pump = line.poweredPump();
        if (pump == null) return 0;
        int moved = 0;
        for (TankFarmBlockEntity tank : line.tanks) {
            if (moved >= want) break;
            if (lox ? !FuelingNetwork.isLoxTank(tank) : !FuelingNetwork.isRp1Tank(tank)) continue;
            FluidStack got = tank.extract(want - moved, false);
            if (got.isEmpty()) continue;
            PropellantId id = PropellantId.fromFluid(got.getFluid());
            int accepted = vehicle.fillFromFarm(id, got.getAmount(), true);
            if (accepted <= 0) continue;
            tank.extract(accepted, true);
            moved += accepted;
        }
        if (moved > 0) {
            pump.usePower();
            pump.noteMoved(moved);
        }
        return moved;
    }

    public void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putString("Step", step.name());
        t.putInt("Ticks", ticks);
        t.putString("Scrub", scrub.name());
        t.putString("ResumeStep", resumeStep.name());
        t.putInt("ResumeTicks", resumeTicks);
        t.putBoolean("Paused", paused);
        t.putInt("Ln2Used", ln2UsedInStep);
        t.putInt("LoadNeed", loadNeedStart);
        t.putInt("LoadAboard", loadAboardStart);
        t.putLong("LoadedAt", loadedAt);
        t.putBoolean("Warmed", warmed);
        t.putInt("SubcoolProp", subcoolPropellant);
        t.putInt("SubcoolUsed", subcoolUsed);
        tag.put("Fueling", t);
    }

    public void load(CompoundTag tag) {
        if (!tag.contains("Fueling")) return;
        CompoundTag t = tag.getCompound("Fueling");
        step = parse(FuelingSequence.Step.values(), t.getString("Step"), FuelingSequence.Step.IDLE);
        ticks = t.getInt("Ticks");
        scrub = parse(FuelingSequence.Scrub.values(), t.getString("Scrub"), FuelingSequence.Scrub.NONE);
        resumeStep = parse(FuelingSequence.Step.values(), t.getString("ResumeStep"), FuelingSequence.Step.IDLE);
        resumeTicks = t.getInt("ResumeTicks");
        paused = t.getBoolean("Paused");
        ln2UsedInStep = t.getInt("Ln2Used");
        loadNeedStart = t.contains("LoadNeed") ? t.getInt("LoadNeed") : -1;
        loadAboardStart = t.getInt("LoadAboard");
        loadedAt = t.contains("LoadedAt") ? t.getLong("LoadedAt") : -1;
        warmed = t.getBoolean("Warmed");
        subcoolPropellant = t.getInt("SubcoolProp");
        subcoolUsed = t.getInt("SubcoolUsed");
    }

    private static <E extends Enum<E>> E parse(E[] values, String name, E fallback) {
        for (E v : values) if (v.name().equals(name)) return v;
        return fallback;
    }

    public boolean paused() { return paused; }
}
