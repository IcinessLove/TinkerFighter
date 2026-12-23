package com.diacletia.tinkerfighter.content.recipe;

import com.diacletia.tinkerfighter.content.item.HotItem;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.IToolPart;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * 加热配方（熔炉 / 高炉）的共用逻辑。产物是"热的 xx"，记录原物品和淬火产物。
 * <ul>
 *   <li>item：固定物品 → 固定淬火产物（生铁锭 → 高碳钢锭）</li>
 *   <li>material：某材料的匠魂部件 → 同部件换成另一材料（生铁部件 → 高碳钢部件）</li>
 *   <li>precursor：前体部件 → 其中记录的最终部件</li>
 * </ul>
 */
public record HeatingLogic(Mode mode, Ingredient input, ItemStack output, @Nullable MaterialId inputMaterial, @Nullable MaterialId outputMaterial)
{
    public enum Mode
    {
        ITEM, MATERIAL, PRECURSOR;

        public String serializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Mode byName(String name)
        {
            return valueOf(name.toUpperCase(Locale.ROOT));
        }
    }

    /** 给配方书 / JEI 看的输入 */
    public Ingredient displayIngredient()
    {
        return switch (mode)
        {
            case ITEM -> input;
            case MATERIAL -> Ingredient.of(TinkerTags.Items.TOOL_PARTS);
            case PRECURSOR -> Ingredient.of(TFItems.PRECURSOR_PART.get());
        };
    }

    /** 淬火后得到的物品；不匹配时返回 null */
    @Nullable
    public ItemStack quenchResult(ItemStack stack)
    {
        if (stack.isEmpty() || stack.is(TFItems.HOT_ITEM.get()))
        {
            return null;
        }
        return switch (mode)
        {
            case ITEM -> input.test(stack) ? output.copy() : null;
            case MATERIAL ->
            {
                if (inputMaterial != null && outputMaterial != null && stack.getItem() instanceof IToolPart part
                        && part.getMaterial(stack).getId().equals(inputMaterial) && part.canUseMaterial(outputMaterial))
                {
                    yield part.withMaterial(outputMaterial);
                }
                yield null;
            }
            case PRECURSOR ->
            {
                if (stack.is(TFItems.PRECURSOR_PART.get()))
                {
                    ItemStack result = PrecursorPartItem.getResult(stack);
                    if (result.isEmpty()) yield null;
                    // 通用前体只能走原来的短配方。钨钢不允许在高炉或普通前体配方中提前出炉。
                    MaterialId material = IMaterialItem.getMaterialFromStack(result).getId();
                    boolean matches = outputMaterial == null ? !TFMaterialIds.TUNGSTEN_STEEL.equals(material) : outputMaterial.equals(material);
                    yield matches ? result : null;
                }
                yield null;
            }
        };
    }

    public boolean matches(Container inv)
    {
        return quenchResult(inv.getItem(0)) != null;
    }

    public ItemStack assemble(Container inv)
    {
        // 快捷移入时原版用简单容器查询 matches。仅在产出时要求普通熔炉，避免自动冶炼直接生成热钨钢。
        if (TFMaterialIds.TUNGSTEN_STEEL.equals(outputMaterial) && !(inv instanceof FurnaceBlockEntity))
        {
            return ItemStack.EMPTY;
        }
        ItemStack stack = inv.getItem(0);
        ItemStack result = quenchResult(stack);
        if (result == null)
        {
            return ItemStack.EMPTY;
        }
        // 熔炉会把自身作为容器传进来，借此拿到世界时间；拿不到时由物品首次 tick 开始计时
        long coolAt = 0;
        if (inv instanceof BlockEntity blockEntity && blockEntity.getLevel() != null)
        {
            coolAt = blockEntity.getLevel().getGameTime() + HotItem.hotTicks(stack);
        }
        return HotItem.create(stack.copyWithCount(1), result, coolAt);
    }

    /** 不进原版配方书和 JEI 的熔炉页（那里只会显示一个空的"热的物品"），改由 JEI 的"淬火"页展示整个流程 */
    public boolean isSpecial()
    {
        return true;
    }

    /* 序列化 */

    public static HeatingLogic fromJson(JsonObject json)
    {
        Mode mode = Mode.byName(GsonHelper.getAsString(json, "mode"));
        Ingredient input = Ingredient.EMPTY;
        ItemStack output = ItemStack.EMPTY;
        MaterialId inputMaterial = null;
        MaterialId outputMaterial = json.has("output_material") ? materialId(GsonHelper.getAsString(json, "output_material")) : null;
        if (mode == Mode.ITEM)
        {
            input = Ingredient.fromJson(GsonHelper.getNonNull(json, "ingredient"));
            output = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
        }
        else if (mode == Mode.MATERIAL)
        {
            inputMaterial = materialId(GsonHelper.getAsString(json, "input_material"));
            if (outputMaterial == null) throw new com.google.gson.JsonSyntaxException("Missing output_material");
        }
        return new HeatingLogic(mode, input, output, inputMaterial, outputMaterial);
    }

    public static HeatingLogic fromNetwork(FriendlyByteBuf buffer)
    {
        Mode mode = buffer.readEnum(Mode.class);
        Ingredient input = Ingredient.fromNetwork(buffer);
        ItemStack output = buffer.readItem();
        MaterialId inputMaterial = buffer.readBoolean() ? materialId(buffer.readUtf()) : null;
        MaterialId outputMaterial = buffer.readBoolean() ? materialId(buffer.readUtf()) : null;
        return new HeatingLogic(mode, input, output, inputMaterial, outputMaterial);
    }

    public void toNetwork(FriendlyByteBuf buffer)
    {
        buffer.writeEnum(mode);
        input.toNetwork(buffer);
        buffer.writeItem(output);
        writeOptional(buffer, inputMaterial);
        writeOptional(buffer, outputMaterial);
    }

    private static void writeOptional(FriendlyByteBuf buffer, @Nullable MaterialId id)
    {
        buffer.writeBoolean(id != null);
        if (id != null)
        {
            buffer.writeUtf(id.toString());
        }
    }

    private static MaterialId materialId(String text)
    {
        ResourceLocation location = new ResourceLocation(text);
        return new MaterialId(location.getNamespace(), location.getPath());
    }
}
