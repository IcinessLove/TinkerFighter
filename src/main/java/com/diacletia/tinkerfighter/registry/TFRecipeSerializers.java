package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.content.recipe.CuringRecipe;
import com.diacletia.tinkerfighter.content.recipe.LaminarLiningRecipe;
import com.diacletia.tinkerfighter.content.recipe.HeatingRecipe;
import com.diacletia.tinkerfighter.content.recipe.PrecursorCastingRecipe;
import com.diacletia.tinkerfighter.content.recipe.TimedCompositeCastingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.mantle.recipe.helper.LoadableRecipeSerializer;
import slimeknights.mantle.recipe.helper.TypeAwareRecipeSerializer;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;

import static com.diacletia.tinkerfighter.registry.TFRegisters.RECIPE_SERIALIZERS;

/** 自定义配方序列化器 */
public final class TFRecipeSerializers
{
    /** 熔炉加热（5 秒） */
    public static final RegistryObject<HeatingRecipe.Serializer<HeatingRecipe.Smelting>> HEATING = RECIPE_SERIALIZERS.register("heating",
            () -> new HeatingRecipe.Serializer<>(HeatingRecipe.Smelting::new, 100));
    /** 高炉加热（2.5 秒） */
    public static final RegistryObject<HeatingRecipe.Serializer<HeatingRecipe.Blasting>> BLAST_HEATING = RECIPE_SERIALIZERS.register("blast_heating",
            () -> new HeatingRecipe.Serializer<>(HeatingRecipe.Blasting::new, 50));
    /** 前体浇铸（浇铸台） */
    public static final RegistryObject<TypeAwareRecipeSerializer<PrecursorCastingRecipe>> PRECURSOR_CASTING = RECIPE_SERIALIZERS.register("precursor_casting",
            () -> LoadableRecipeSerializer.of(PrecursorCastingRecipe.LOADER, TinkerRecipeTypes.CASTING_TABLE));

    /** 固定冷却时间的复合浇铸（浇铸台）：胶合木、浸脂木部件 */
    public static final RegistryObject<TypeAwareRecipeSerializer<TimedCompositeCastingRecipe>> TIMED_COMPOSITE_CASTING = RECIPE_SERIALIZERS.register("timed_composite_casting",
            () -> LoadableRecipeSerializer.of(TimedCompositeCastingRecipe.LOADER, TinkerRecipeTypes.CASTING_TABLE));
    /** 固化（工匠站 / 工匠砧）：胶合木工具 + 胶合木板 */
    public static final RegistryObject<RecipeSerializer<CuringRecipe>> CURING = RECIPE_SERIALIZERS.register("curing",
            () -> LoadableRecipeSerializer.of(CuringRecipe.LOADER));

    public static final RegistryObject<RecipeSerializer<LaminarLiningRecipe>> LAMINAR_LINING = RECIPE_SERIALIZERS.register("laminar_lining",
            () -> LoadableRecipeSerializer.of(LaminarLiningRecipe.LOADER));

    private TFRecipeSerializers() {}

    static void init() {}
}
