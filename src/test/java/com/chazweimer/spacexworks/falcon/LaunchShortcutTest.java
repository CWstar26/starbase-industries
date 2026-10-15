package com.chazweimer.spacexworks.falcon;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Cleanup: TEST SHORTCUT `/spacexworks_test launch <console>`. */
class LaunchShortcutTest {
    private static String src(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/" + path));
    }

    @Test
    void nothingMissingWhenTheChecklistIsGo() {
        assertTrue(LaunchShortcut.missing(true, true, true, true, true, true, false, false, false, false).isEmpty());
    }

    @Test
    void listsEveryBlockerInChecklistOrder() {
        List<String> m = LaunchShortcut.missing(false, false, false, false, false, false, true, false, false, false);
        assertEquals(List.of("previous flight/scrub record not cleared",
                "engines (9 sea-level + MVac, none failed or due refurbish)", "TEA-TEB",
                "recovery hardware (4 grid fins + 4 landing legs)", "umbilicals", "full load", "weather NO-GO"), m);
        assertEquals(List.of("weather NO-GO"), LaunchShortcut.missing(true, true, true, true, true, false, false, false, false, false));
    }

    @Test
    void refusalUsesTheRequiredPrefix() {
        assertEquals("TEST SHORTCUT: launch not started: TEA-TEB, full load", LaunchShortcut.refusal(List.of("TEA-TEB", "full load")));
    }

    @Test
    void commandIsOpOnlyAndGoesThroughTheNormalCountdown() throws Exception {
        String cmd = src("dev/DevTestCommands.java");
        assertTrue(cmd.contains("requires(s -> s.hasPermission(2))"));
        assertTrue(cmd.contains("Commands.literal(\"launch\").then(Commands.argument(\"console\", BlockPosArgument.blockPos())"));
        String console = src("falcon/LaunchConsoleBlockEntity.java");
        int start = console.indexOf("public java.util.List<String> testLaunch()");
        String body = console.substring(start, console.indexOf("public void abortCountdown()", start));
        assertTrue(body.contains("PropellantLoad.loxMb()") && body.contains("PropellantLoad.rp1Mb()"), "fills to the full load");
        assertTrue(body.contains("ModMerlin.TEA_TEB") && body.contains("if (!cartridgeLoaded())"), "TEA-TEB only if empty");
        assertTrue(body.contains("toggleUmbilicals()"));
        assertTrue(body.contains("requestCountdown();"), "normal path, locked checklist decides");
        assertFalse(body.contains("countdown = COUNTDOWN_TICKS"), "never starts the countdown itself");
    }

    @Test
    void staleStaticFireCommentFixed() throws Exception {
        String console = src("falcon/LaunchConsoleBlockEntity.java");
        assertFalse(console.contains("full 12,015 mB on board"));
        assertTrue(console.contains("476,000 mB"));
    }

    @Test
    void fullLoadIs476000() {
        assertEquals(476_000, com.chazweimer.spacexworks.propellant.PropellantLoad.loxMb()
                + com.chazweimer.spacexworks.propellant.PropellantLoad.rp1Mb());
    }
}
