package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LaunchPowerTest {
    private static final class Fake implements LaunchPower.Buffer {
        int energy;
        int writes;
        Fake(int energy) { this.energy = energy; }
        public int stored() { return energy; }
        public void set(int value) { energy = value; writes++; }
    }

    private static String src(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/" + path));
    }

    private static String between(String text, String start, String end) {
        int a = text.indexOf(start);
        assertTrue(a >= 0, start);
        int b = text.indexOf(end, a + start.length());
        assertTrue(b > a, end);
        return text.substring(a, b);
    }

    @Test
    void takesExactlyFiveMillionRf() throws Exception {
        assertEquals(5_000_000, LaunchPower.COST_RF);
        assertEquals(LaunchPower.COST_RF, com.chazweimer.spacexworks.gigabay.GigaBayMath.BUFFER_CAPACITY);
        Fake full = new Fake(5_000_000);
        assertTrue(LaunchPower.consume(full));
        assertEquals(0, full.energy);
        assertEquals(1, full.writes);
        Fake more = new Fake(5_000_123);
        assertTrue(LaunchPower.consume(more));
        assertEquals(123, more.energy, "exactly 5,000,000 RF deducted");
        assertFalse(LaunchPower.consume(full), "an empty buffer cannot pay for a second launch");
        assertEquals(0, full.energy);
        assertTrue(src("falcon/StrongbackBlockEntity.java").contains("return LaunchPower.consume(power);"));
    }

    @Test
    void refusesWhenShortAndTakesNothing() {
        for (int amount : new int[] {0, 1, 1_000_000, 4_999_999}) {
            Fake f = new Fake(amount);
            assertFalse(LaunchPower.enough(amount));
            assertFalse(LaunchPower.consume(f));
            assertEquals(amount, f.energy);
            assertEquals(0, f.writes);
        }
        assertTrue(LaunchPower.enough(5_000_000));
    }

    @Test
    void chargedAtLiftoffAndRefusedWithAMessage() throws Exception {
        String console = src("falcon/LaunchConsoleBlockEntity.java");
        String request = between(console, "public void requestCountdown()", "private void refuseNoPower");
        assertTrue(request.indexOf("refuseNoPower(server, sb)") < request.indexOf("countdown = COUNTDOWN_TICKS"));
        assertFalse(request.contains("consumeLaunchPower"), "starting the countdown does not charge");
        String launch = between(console, "private void launch(ServerLevel server", "private static void roastPad");
        int charge = launch.indexOf("powerSource.consumeLaunchPower()");
        assertTrue(charge >= 0);
        assertTrue(launch.indexOf("!stepsReady(vehicle)") < charge);
        assertTrue(charge < launch.indexOf("snapshot(vehicle);"));
        assertTrue(charge < launch.indexOf("slots.removeItem(SLOT_TEA_TEB, 1)"));
        assertTrue(launch.substring(charge, launch.indexOf("snapshot(vehicle);")).contains("refuseNoPower(server, powerSource);"));
        assertEquals(2, console.split("consumeLaunchPower\\(\\)", -1).length, "one deduction point");
        assertFalse(between(console, "public String startStaticFire()", "public boolean staticFireAvailable()")
                .contains("consumeLaunchPower"), "static fire is not a launch");
        String lang = Files.readString(Path.of("src/main/resources/assets/spacexworks/lang/en_us.json"));
        String message = JsonParser.parseString(lang).getAsJsonObject().get(LaunchPower.REFUSED).getAsString();
        assertTrue(message.startsWith("Launch refused:"));
        assertTrue(message.contains("%s RF"));
    }

    @Test
    void operatorShortcutFillsTheBufferAndPortStaysInsertOnly() throws Exception {
        String console = src("falcon/LaunchConsoleBlockEntity.java");
        String shortcut = between(console, "public java.util.List<String> testLaunch()", "public void abortCountdown()");
        assertTrue(shortcut.indexOf("sb.fillPowerForTest();") >= 0);
        assertTrue(shortcut.indexOf("sb.fillPowerForTest();") < shortcut.indexOf("requestCountdown();"));
        String sb = src("falcon/StrongbackBlockEntity.java");
        assertTrue(sb.contains("super(POWER_CAPACITY, POWER_CAPACITY, 0);"), "external extraction remains disabled");
        assertTrue(src("dev/DevTestCommands.java").contains("requires(s -> s.hasPermission(2))"));
        Path root = Path.of("src/main/java/com/chazweimer/spacexworks");
        try (var files = Files.walk(root)) {
            for (Path file : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                if (Files.readString(file).contains(".fillPowerForTest()")) {
                    assertEquals("LaunchConsoleBlockEntity.java", file.getFileName().toString());
                }
            }
        }
    }
}
