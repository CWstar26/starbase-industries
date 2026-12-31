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

    public record Ing(String id, boolean tag, int count) {
        public boolean matches(ItemStack stack) {
            if (stack.isEmpty()) return false;
            if (tag) return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(id)));
            return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(id);
        }
    }

    public record Recipe(WorksKind kind, String name, List<Ing> inputs, String output, int outputCount,
                         int seconds, String merlin, boolean catalyst) {}

    private static Ing item(String id, int n) { return new Ing(id, false, n); }
    private static Ing tag(String id, int n) { return new Ing(id, true, n); }

    private static final List<Recipe> ALL = new ArrayList<>();

    private static void add(WorksKind kind, String name, int seconds, String output, int count, String merlin,
                            boolean catalyst, Ing... inputs) {
        ALL.add(new Recipe(kind, name, List.of(inputs), output, count, seconds, merlin, catalyst));
    }

    static {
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
