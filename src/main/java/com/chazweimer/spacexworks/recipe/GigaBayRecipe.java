package com.chazweimer.spacexworks.recipe;

import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.registry.ModGigaBay;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import com.chazweimer.spacexworks.merlin.MerlinRolls;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Giga Bay assembly recipe ({@code spacexworks:giga_bay}). Matches against the bay's whole input
 * inventory: every counted ingredient and the required number of test-passed Merlins (flight-ready
 * {@code merlin_engine} items with engine stats, by type) must be present. The machine that consumes
 * it is pending the multiblock definition.
 */
public final class GigaBayRecipe implements Recipe<RecipeInput> {
    public static final RecipeSerializer<GigaBayRecipe> SERIALIZER = new Serializer();

    public record CountedIngredient(Ingredient ingredient, int count) {
        public static final Codec<CountedIngredient> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(CountedIngredient::ingredient),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(CountedIngredient::count)
        ).apply(i, CountedIngredient::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, CountedIngredient> STREAM = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, CountedIngredient::ingredient,
                ByteBufCodecs.VAR_INT, CountedIngredient::count, CountedIngredient::new);
    }

    /** Test-passed Merlins required, by type. */
    public record Merlins(int seaLevel, int mvac) {
        public static final Merlins NONE = new Merlins(0, 0);
        public static final Codec<Merlins> CODEC = RecordCodecBuilder.create(i -> i.group(
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("sea_level", 0).forGetter(Merlins::seaLevel),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("mvac", 0).forGetter(Merlins::mvac)
        ).apply(i, Merlins::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Merlins> STREAM = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Merlins::seaLevel, ByteBufCodecs.VAR_INT, Merlins::mvac, Merlins::new);

        public int required(MerlinType type) {
            return type == MerlinType.MVAC ? mvac : seaLevel;
        }
    }

    /**
     * Optional refurbish input (Q37): one worn engine of {@code engine_type} in the bay's refurbish slot. The
     * output is that engine, keeping its efficiency, flight count and history (all item data), with the locked
     * refurbish re-roll applied exactly as the crafting refurbish does it ({@link MerlinRolls#rollRefurbEfficiency}:
     * a fresh roll floored at old efficiency + 5). No amounts live here; energy and time stay in the JSON.
     */
    public record Refurbish(MerlinType engineType) {
        public static final Codec<Refurbish> CODEC = RecordCodecBuilder.create(i -> i.group(
                MerlinType.CODEC.fieldOf("engine_type").forGetter(Refurbish::engineType)
        ).apply(i, Refurbish::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Refurbish> STREAM = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.map(id -> MerlinType.parse(id).getOrThrow(), MerlinType::id), Refurbish::engineType, Refurbish::new);

        public boolean accepts(ItemStack stack) {
            return isRefurbishable(stack) && MerlinData.typeOf(stack) == engineType;
        }
    }

    /** Bay input that also exposes the refurbish slot. */
    public interface BayInput extends RecipeInput {
        ItemStack refurbishEngine();
    }

    /** A worn engine: a Merlin with engine stats that is not marked failed. */
    public static boolean isRefurbishable(ItemStack stack) {
        return com.chazweimer.spacexworks.merlin.EngineFitness.refurbishable(
                MerlinData.isEngine(stack) && MerlinData.hasEngineStats(stack), MerlinData.isFailed(stack));
    }

    /** The refurbished engine: a copy of the worn one (efficiency, flight count, history kept), re-rolled. */
    public static ItemStack refurbished(ItemStack worn, MerlinRolls.Roll roll) {
        ItemStack out = worn.copyWithCount(1);
        int efficiency = MerlinRolls.rollRefurbEfficiency(MerlinData.efficiency(worn), roll);
        MerlinData.writeEngine(out, efficiency, MerlinData.flightCount(worn), MerlinData.typeOf(worn));
        MerlinData.markRefurbished(out);
        return out;
    }

    private final List<CountedIngredient> ingredients;
    private final Merlins merlins;
    private final int energy;
    private final int time;
    private final ItemStack result;
    private final Optional<Refurbish> refurbish;

    public GigaBayRecipe(List<CountedIngredient> ingredients, Merlins merlins, int energy, int time, ItemStack result) {
        this(ingredients, merlins, energy, time, result, Optional.empty());
    }

    public GigaBayRecipe(List<CountedIngredient> ingredients, Merlins merlins, int energy, int time, ItemStack result,
            Optional<Refurbish> refurbish) {
        this.refurbish = refurbish;
        this.ingredients = List.copyOf(ingredients);
        this.merlins = merlins;
        this.energy = energy;
        this.time = time;
        this.result = result;
    }

    public List<CountedIngredient> ingredients() { return ingredients; }
    public Merlins merlins() { return merlins; }

    /** Total ingredient count (counted items, Merlins, refurbish engine), used for recipe priority. */
    public int ingredientWeight() {
        int total = merlins.seaLevel() + merlins.mvac() + (refurbish.isPresent() ? 1 : 0);
        for (CountedIngredient c : ingredients) {
            total += c.count();
        }
        return total;
    }
    public int energy() { return energy; }
    public int time() { return time; }
    public ItemStack result() { return result; }
    public Optional<Refurbish> refurbish() { return refurbish; }

    /** True when the stack is a test-passed (flight-ready) Merlin of the given type. */
    public static boolean isTestPassed(ItemStack stack, MerlinType type) {
        return MerlinData.installable(stack) && MerlinData.typeOf(stack) == type;
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        if (refurbish.isPresent()) {
            if (!(input instanceof BayInput bay) || !refurbish.get().accepts(bay.refurbishEngine())) return false;
        }
        for (MerlinType type : MerlinType.values()) {
            int need = merlins.required(type);
            if (need == 0) continue;
            int have = 0;
            for (int i = 0; i < input.size(); i++) {
                ItemStack stack = input.getItem(i);
                if (isTestPassed(stack, type)) have += stack.getCount();
            }
            if (have < need) return false;
        }
        for (CountedIngredient counted : ingredients) {
            int have = 0;
            for (int i = 0; i < input.size(); i++) {
                ItemStack stack = input.getItem(i);
                if (!stack.isEmpty() && counted.ingredient().test(stack)) have += stack.getCount();
            }
            if (have < counted.count()) return false;
        }
        return true;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        ingredients.forEach(c -> list.add(c.ingredient()));
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModGigaBay.GIGA_BAY_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModGigaBay.GIGA_BAY_TYPE.get();
    }

    private static final class Serializer implements RecipeSerializer<GigaBayRecipe> {
        private static final MapCodec<GigaBayRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                CountedIngredient.CODEC.listOf().fieldOf("ingredients").forGetter(GigaBayRecipe::ingredients),
                Merlins.CODEC.optionalFieldOf("merlins", Merlins.NONE).forGetter(GigaBayRecipe::merlins),
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("energy").forGetter(GigaBayRecipe::energy),
                ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(GigaBayRecipe::time),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(GigaBayRecipe::result),
                Refurbish.CODEC.optionalFieldOf("refurbish").forGetter(GigaBayRecipe::refurbish)
        ).apply(i, GigaBayRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, GigaBayRecipe> STREAM = StreamCodec.composite(
                CountedIngredient.STREAM.apply(ByteBufCodecs.list()), GigaBayRecipe::ingredients,
                Merlins.STREAM, GigaBayRecipe::merlins,
                ByteBufCodecs.VAR_INT, GigaBayRecipe::energy,
                ByteBufCodecs.VAR_INT, GigaBayRecipe::time,
                ItemStack.STREAM_CODEC, GigaBayRecipe::result,
                ByteBufCodecs.optional(Refurbish.STREAM), GigaBayRecipe::refurbish,
                GigaBayRecipe::new);

        @Override
        public MapCodec<GigaBayRecipe> codec() { return CODEC; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, GigaBayRecipe> streamCodec() { return STREAM; }
    }
}
