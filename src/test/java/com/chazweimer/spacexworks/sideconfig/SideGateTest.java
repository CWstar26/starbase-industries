package com.chazweimer.spacexworks.sideconfig;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** B1 capability gating: off exposes nothing, output only extracts, input only inserts; blocked calls never run. */
class SideGateTest {
    private static final String HANDLER = "handler";

    @Test
    void offExposesNothing() {
        assertNull(SideGate.expose(FaceMode.OFF, () -> HANDLER));
        assertNull(SideGate.expose(null, () -> HANDLER));
        assertSame(HANDLER, SideGate.expose(FaceMode.INPUT, () -> HANDLER));
        assertSame(HANDLER, SideGate.expose(FaceMode.OUTPUT, () -> HANDLER));
    }

    @Test
    void outputAllowsExtractionOnly() {
        AtomicInteger calls = new AtomicInteger();
        assertEquals("rejected", SideGate.insert(FaceMode.OUTPUT, "rejected", () -> { calls.incrementAndGet(); return "inserted"; }));
        assertEquals(0, SideGate.insertAmount(FaceMode.OUTPUT, () -> { calls.incrementAndGet(); return 500; }));
        assertFalse(SideGate.canInsert(FaceMode.OUTPUT, () -> { calls.incrementAndGet(); return true; }));
        assertEquals(0, calls.get(), "a blocked insert never reaches the real handler");
        assertEquals("taken", SideGate.extract(FaceMode.OUTPUT, "nothing", () -> "taken"));
        assertEquals(300, SideGate.extractAmount(FaceMode.OUTPUT, () -> 300));
        assertTrue(SideGate.canExtract(FaceMode.OUTPUT, () -> true));
    }

    @Test
    void inputAllowsInsertionOnly() {
        AtomicInteger calls = new AtomicInteger();
        assertEquals("nothing", SideGate.extract(FaceMode.INPUT, "nothing", () -> { calls.incrementAndGet(); return "taken"; }));
        assertEquals(0, SideGate.extractAmount(FaceMode.INPUT, () -> { calls.incrementAndGet(); return 300; }));
        assertFalse(SideGate.canExtract(FaceMode.INPUT, () -> { calls.incrementAndGet(); return true; }));
        assertEquals(0, calls.get());
        assertEquals("inserted", SideGate.insert(FaceMode.INPUT, "rejected", () -> "inserted"));
        assertEquals(500, SideGate.insertAmount(FaceMode.INPUT, () -> 500));
        assertTrue(SideGate.canInsert(FaceMode.INPUT, () -> true));
        assertFalse(SideGate.canInsert(FaceMode.INPUT, () -> false), "the real handler's own rules still apply");
    }

    @Test
    void offBlocksEverything() {
        assertEquals(0, SideGate.insertAmount(FaceMode.OFF, () -> 1));
        assertEquals(0, SideGate.extractAmount(FaceMode.OFF, () -> 1));
        assertEquals("r", SideGate.insert(FaceMode.OFF, "r", () -> "x"));
        assertEquals("n", SideGate.extract(FaceMode.OFF, "n", () -> "x"));
    }

    /** Q3: no side = the default (input) mode on every machine, whatever its faces are set to. */
    @Test
    void noSideQueryUsesTheInputDefault() {
        SideConfig config = new SideConfig();
        for (int face = 0; face < SideConfig.FACES; face++) {
            config.set(face, face % 2 == 0 ? FaceMode.OFF : FaceMode.OUTPUT);
        }
        FaceMode mode = config.get(SideConfig.NO_SIDE);
        assertEquals(FaceMode.INPUT, mode);
        assertSame(HANDLER, SideGate.expose(mode, () -> HANDLER), "still exposed");
        assertEquals(500, SideGate.insertAmount(mode, () -> 500), "inserts");
        assertEquals(0, SideGate.extractAmount(mode, () -> 300), "never extracts");
    }

    @Test
    void standsVehicleAndPortsAllGateTheNoSideQuery() throws Exception {
        assertTrue(src("sideconfig/Gated.java").contains("side == null ? SideConfig.NO_SIDE"));
        String stand = src("stand/TestStandBlockEntity.java");
        String vehicle = src("falcon/FalconVehicleBlockEntity.java");
        String port = src("gigabay/GigaBayPortBlockEntity.java");
        for (String s : new String[] {stand, vehicle, port}) {
            assertFalse(s.contains("if (side == null)"), "no ungated no-side branch");
            assertFalse(s.contains("side == null ? all"), "no ungated no-side branch");
        }
        assertTrue(stand.contains("Gated.fluids(fluids, com.chazweimer.spacexworks.sideconfig.Gated.mode(sideConfig, side))"));
        assertTrue(vehicle.contains("return com.chazweimer.spacexworks.sideconfig.Gated.items(all, com.chazweimer.spacexworks.sideconfig.Gated.mode(sideConfig, side))"));
        assertTrue(port.contains("Gated.mode(sideConfig, side)"));
    }

    private static String src(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/" + path));
    }

    /** Minecraft classes are not on the unit-test classpath, so the wiring is checked in the source. */
    @Test
    void everyPortedMachineRoutesItsCapabilitiesThroughTheGate() throws Exception {
        String gated = src("sideconfig/Gated.java");
        for (String call : new String[] {"insertItem", "extractItem", "fill(", "drain(", "receiveEnergy", "extractEnergy"}) {
            assertTrue(gated.contains("public") && gated.contains(call), call);
        }
        assertEquals(2, gated.split("SideGate.extract\\(mode, FluidStack.EMPTY").length - 1, "both drain overloads gated");
        String stand = src("stand/TestStandBlockEntity.java");
        assertTrue(stand.contains("Gated.fluids(fluids"));
        assertTrue(stand.contains("Gated.items("));
        assertFalse(stand.contains("side == Direction.DOWN"), "faces are set by mode, not hard-wired");
        String vehicle = src("falcon/FalconVehicleBlockEntity.java");
        assertTrue(vehicle.contains("Gated.items(all"));
        assertTrue(src("registry/ModFalcon.java").contains("FalconVehicleBlockEntity::itemHandler"));
        String port = src("gigabay/GigaBayPortBlockEntity.java");
        assertTrue(port.contains("Gated.energy(bay.energyStorage()"));
        assertTrue(port.contains("Gated.items(bay.portItems()"));
        assertTrue(port.contains("Gated.fluids("));
        String host = src("sideconfig/SideConfigHost.java");
        assertTrue(host.contains("invalidateCapabilities"), "pipes must re-query after a change");
        assertTrue(host.contains("sendBlockUpdated"), "the client copy must be resynced");
        for (String be : new String[] {"stand/TestStandBlockEntity.java", "falcon/FalconVehicleBlockEntity.java", "gigabay/GigaBayPortBlockEntity.java"}) {
            String s = src(be);
            assertTrue(s.contains("implements") && s.contains("SideConfigHost"), be);
            assertTrue(s.split("SideConfigHost.save\\(sideConfig, tag\\)").length - 1 >= 2, be + " saves and syncs the modes");
            assertTrue(s.split("SideConfigHost.load\\(sideConfig").length - 1 >= 2, be + " loads saved and synced modes");
        }
    }
}
