package com.chazweimer.spacexworks.recipe;

import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.merlin.MerlinRolls;
import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.registry.ModMerlin;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Shapeless crafting refurbishment. The engine plus the material list must fill a 3×3 grid,
 * so the material list is at most eight items.
 */
public final class MerlinRefurbishmentRecipe implements CraftingRecipe {
    public static final RecipeSerializer<MerlinRefurbishmentRecipe> SERIALIZER = new Serializer();

    private final MerlinType engineType;
    private final List<Ingredient> materials;

    public MerlinRefurbishmentRecipe(MerlinType engineType, List<Ingredient> materials) {
        this.engineType = engineType;
        this.materials = List.copyOf(materials);
    }

    public MerlinType engineType() {
        return engineType;
    }

    public List<Ingredient> materials() {
        return materials;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean foundEngine = false;
        List<Ingredient> needed = new ArrayList<>(materials);
        for (int index = 0; index < input.size(); index++) {
            ItemStack stack = input.getItem(index);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModMerlin.ENGINE.get())) {
                if (foundEngine || MerlinData.typeOf(stack) != engineType || !MerlinData.hasEngineStats(stack)) {
                    return false;
                }
                foundEngine = true;
                continue;
            }
            int match = -1;
            for (int material = 0; material < needed.size(); material++) {
                if (needed.get(material).test(stack)) {
                    match = material;
                    break;
                }
            }
            if (match < 0) {
                return false;
            }
            needed.remove(match);
        }
        return foundEngine && needed.isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack engine = ItemStack.EMPTY;
        for (int index = 0; index < input.size(); index++) {
            ItemStack stack = input.getItem(index);
            if (stack.is(ModMerlin.ENGINE.get()) && MerlinData.typeOf(stack) == engineType) {
                engine = stack;
                break;
            }
        }
        if (!MerlinData.hasEngineStats(engine)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = engine.copyWithCount(1);
        int efficiency = MerlinRolls.rollRefurbEfficiency(MerlinData.efficiency(engine), RandomSource.create()::nextInt);
        MerlinData.writeEngine(result, efficiency, MerlinData.flightCount(engine), engineType);
        MerlinData.markRefurbished(result);
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= materials.size() + 1;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        ItemStack stack = new ItemStack(ModMerlin.ENGINE.get());
        MerlinData.writeEngine(stack, MerlinRolls.MAX_EFFICIENCY, 0, engineType);
        return stack;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(Ingredient.of(ModMerlin.ENGINE.get()));
        ingredients.addAll(materials);
        return ingredients;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return RecipeType.CRAFTING;
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.MISC;
    }

    private static final class Serializer implements RecipeSerializer<MerlinRefurbishmentRecipe> {
        private static final MapCodec<MerlinRefurbishmentRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                MerlinType.CODEC.fieldOf("engine_type").forGetter(MerlinRefurbishmentRecipe::engineType),
                Ingredient.CODEC.listOf().fieldOf("materials").forGetter(MerlinRefurbishmentRecipe::materials)
        ).apply(instance, MerlinRefurbishmentRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, MerlinRefurbishmentRecipe> STREAM = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.map(id -> MerlinType.parse(id).getOrThrow(), MerlinType::id),
                MerlinRefurbishmentRecipe::engineType,
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()),
                MerlinRefurbishmentRecipe::materials,
                MerlinRefurbishmentRecipe::new);

        @Override
        public MapCodec<MerlinRefurbishmentRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MerlinRefurbishmentRecipe> streamCodec() {
            return STREAM;
        }
    }
}
