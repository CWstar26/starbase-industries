package com.chazweimer.spacexworks.works;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Machine recipes for the Phase 3 processors. Inputs and outputs reuse the existing part and component recipes,
 * so the crafting-table routes stay as the fallback and the machines are an extra route. Ingredient amounts that
 * are not locked are Mod Builder's choice.
 */
public final class WorksRecipes {
    private WorksRecipes() {}

    public record Ing(String id, boolean tag, int count, String merlinType) {
        public Ing(String id, boolean tag, int count) { this(id, tag, count, null); }
        public boolean matches(ItemStack stack) {
            if (stack.isEmpty()) return false;
            if (tag) return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(id)));
            if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(id)) return false;
            if (merlinType != null) {
                var t = com.chazweimer.spacexworks.merlin.MerlinData.typeOf(stack);
                return "mvac".equals(merlinType) ? t == com.chazweimer.spacexworks.merlin.MerlinType.MVAC
                        : t == com.chazweimer.spacexworks.merlin.MerlinType.SEA_LEVEL;
            }
            return true;
        }
    }

    public record Recipe(WorksKind kind, String name, List<Ing> inputs, String output, int outputCount,
                         int seconds, String merlin, boolean catalyst) {}

    private static Ing item(String id, int n) { return new Ing(id, false, n); }
    private static Ing merlinSeaLevel() {
        return new Ing("spacexworks:untested_merlin", false, 1, "sea-level");
    }

    private static Ing tag(String id, int n) { return new Ing(id, true, n); }

    private static final List<Recipe> ALL = new ArrayList<>();

    private static void add(WorksKind kind, String name, int seconds, String output, int count, String merlin,
                            boolean catalyst, Ing... inputs) {
        ALL.add(new Recipe(kind, name, List.of(inputs), output, count, seconds, merlin, catalyst));
    }

    static {
        // Payload bay (locked: 30 s, 200 RF/t). My choice, not locked: integrates a payload fairing with a mission
        // patch; the patch stays in the bay (catalyst).
        add(WorksKind.PAYLOAD_BAY, "payload_integration", Phase3Tuning.PAYLOAD_SECONDS, "spacexworks:payload_fairing", 1,
                null, true, item("spacexworks:payload_fairing", 1), item("spacexworks:mission_patch", 1));

        // Fairing station (locked: 1 pair per 60 s, 150 RF/t). My choice, not locked: inputs are the vanilla-fallback
        // payload fairing inputs.
        add(WorksKind.FAIRING_STATION, "payload_fairing", Phase3Tuning.FAIRING_SECONDS, "spacexworks:payload_fairing", 1,
                null, false, tag("c:plates/steel", 3), tag("c:rods/steel", 2), tag("c:gears/steel", 1));
        // Avionics bench (locked: 1 per 30 s, 80 RF/t). My choice, not locked: makes an engine controller from the
        // vanilla-fallback inputs.
        add(WorksKind.AVIONICS_BENCH, "engine_controller", Phase3Tuning.AVIONICS_SECONDS, "spacexworks:engine_controller", 1,
                null, false, item("spacexworks:wiring_harness", 2), item("spacexworks:circuit_board", 3),
                tag("c:gears/steel", 1));

        // Ignition Chemistry Lab (locked: 1 TEA-TEB per 20 s, 120 RF/t). My choice, not locked: inputs are the
        // vanilla-fallback TEA-TEB inputs.
        add(WorksKind.CHEM_LAB, "tea_teb", Phase3Tuning.CHEM_LAB_SECONDS, "spacexworks:tea_teb", 1, null, false,
                item("spacexworks:tea_teb_charge", 1), item("minecraft:ghast_tear", 1), tag("c:rods/steel", 1));

        // 3D Printer (locked: 1 block, 30 s, 200 RF/t, reusable template). Locked list: injector faceplate, cooled
        // chamber, nozzle jacket, turbopump housing (turbopump assembly). My choice, not locked: ingot inputs.
        add(WorksKind.PRINTER_3D, "injector_faceplate", Phase3Tuning.PRINTER_SECONDS, "spacexworks:injector_faceplate", 1,
                null, false, tag("c:ingots/steel", 2), tag("c:ingots/copper", 3));
        add(WorksKind.PRINTER_3D, "cooled_chamber", Phase3Tuning.PRINTER_SECONDS, "spacexworks:cooled_chamber", 1,
                null, false, tag("c:ingots/steel", 4), tag("c:ingots/copper", 2), item("minecraft:diamond", 1));
        add(WorksKind.PRINTER_3D, "nozzle_jacket", Phase3Tuning.PRINTER_SECONDS, "spacexworks:nozzle_jacket", 1,
                null, false, tag("c:ingots/steel", 2), tag("c:ingots/copper", 2));
        add(WorksKind.PRINTER_3D, "turbopump_assembly", Phase3Tuning.PRINTER_SECONDS, "spacexworks:turbopump_assembly", 1,
                null, false, tag("c:ingots/steel", 3), tag("c:ingots/copper", 3));

        // Engine Assembly Bay (locked: Merlin 60 s, Raptor 120 s, 300 RF/t). My choice, not locked: inputs are the
        // same parts as the vanilla-fallback Merlin recipes.
        add(WorksKind.ENGINE_BAY, "merlin_sea_level", Phase3Tuning.ENGINE_BAY_MERLIN_SECONDS, "spacexworks:untested_merlin", 1,
                "sea-level", false, item("minecraft:clock", 1), item("spacexworks:turbopump_assembly", 1),
                item("spacexworks:injector_faceplate", 1), item("spacexworks:cooled_chamber", 1),
                item("spacexworks:nozzle_jacket", 1), item("spacexworks:engine_controller", 1),
                item("spacexworks:thrust_gimbal", 1), item("spacexworks:wiring_harness", 1), item("spacexworks:cryo_seal", 1));
        add(WorksKind.ENGINE_BAY, "merlin_mvac", Phase3Tuning.ENGINE_BAY_MERLIN_SECONDS, "spacexworks:untested_merlin", 1,
                "mvac", false, merlinSeaLevel(), item("spacexworks:nozzle_extension", 1), tag("c:plates/steel", 1),
                item("spacexworks:cryo_seal", 1));
        // Raptor (Phase 4): an untested Raptor, tested on the engine test stand on methalox. My choice, not locked: inputs (unchanged from Phase 3).
        add(WorksKind.ENGINE_BAY, "raptor", Phase3Tuning.ENGINE_BAY_RAPTOR_SECONDS, "spacexworks:untested_raptor", 1,
                null, false, item("spacexworks:turbopump_assembly", 2), item("spacexworks:injector_faceplate", 1),
                item("spacexworks:cooled_chamber", 2), item("spacexworks:nozzle_jacket", 1),
                item("spacexworks:engine_controller", 1), item("spacexworks:thrust_gimbal", 1),
                item("spacexworks:wiring_harness", 2), item("spacexworks:cryo_seal", 2), tag("c:plates/steel", 4));

        // Precision Machining Center (locked: 15 s, 150 RF/t). "Keeps the simple parts." My choice, not locked: which
        // parts and inputs (same inputs as their crafting recipes).
        add(WorksKind.MACHINING_CENTER, "steel_gear", Phase3Tuning.MACHINING_SECONDS, "spacexworks:steel_gear", 1, null,
                false, tag("c:plates/steel", 3), tag("c:rods/steel", 1));
        add(WorksKind.MACHINING_CENTER, "valve", Phase3Tuning.MACHINING_SECONDS, "spacexworks:valve", 1, null,
                false, tag("c:rods/steel", 1), tag("c:plates/steel", 2), tag("c:plates/copper", 1));
        add(WorksKind.MACHINING_CENTER, "cryo_seal", Phase3Tuning.MACHINING_SECONDS, "spacexworks:cryo_seal", 1, null,
                false, tag("c:plates/steel", 1), tag("spacexworks:cryo_sealants", 1));
        add(WorksKind.MACHINING_CENTER, "nozzle_extension", Phase3Tuning.MACHINING_SECONDS, "spacexworks:nozzle_extension", 1,
                null, false, tag("c:plates/steel", 5), tag("c:plates/copper", 2));

        // Steel Forge (locked): 2 iron + 1 coal -> 1 steel ingot, 10 s.
        add(WorksKind.STEEL_FORGE, "steel_ingot", Phase3Tuning.STEEL_FORGE_SECONDS, "spacexworks:steel_ingot", 1, null,
                false, tag("c:ingots/iron", 2), item("minecraft:coal", 1));
        // Rolling Mill (locked: 5 s, 80 RF/t, ingots -> plates/rods). My choice, not locked: yields.
        // 1 steel ingot -> 2 steel plates; 1 steel ingot -> 4 steel rods; 1 copper ingot -> 1 copper plate.
        add(WorksKind.ROLLING_MILL, "steel_plate", Phase3Tuning.ROLLING_MILL_SECONDS, "spacexworks:steel_plate", 2, null,
                false, tag("c:ingots/steel", 1));
        add(WorksKind.ROLLING_MILL, "steel_rod", Phase3Tuning.ROLLING_MILL_SECONDS, "spacexworks:steel_rod", 4, null,
                false, tag("c:ingots/steel", 1));
        add(WorksKind.ROLLING_MILL, "copper_plate", Phase3Tuning.ROLLING_MILL_SECONDS, "spacexworks:copper_plate", 1, null,
                false, tag("c:ingots/copper", 1));
    }

    public static List<Recipe> all() { return List.copyOf(ALL); }

    public static List<Recipe> forKind(WorksKind kind) {
        return ALL.stream().filter(r -> r.kind() == kind).toList();
    }

    /** Total items in the slots matching the ingredient. */
    public static int available(Ing ing, List<ItemStack> slots) {
        int n = 0;
        for (ItemStack s : slots) if (ing.matches(s)) n += s.getCount();
        return n;
    }

    public static boolean hasInputs(Recipe r, List<ItemStack> slots) {
        for (Ing ing : r.inputs()) if (available(ing, slots) < ing.count()) return false;
        return true;
    }

    /** True if any input slot holds something. */
    public static boolean anyInput(List<ItemStack> slots) {
        for (ItemStack s : slots) if (!s.isEmpty()) return true;
        return false;
    }
}
